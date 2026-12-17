package tw.edu.nccu.memedetective.image;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tw.edu.nccu.memedetective.ranking.BackendExecutors;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;
import tw.edu.nccu.memedetective.ranking.ImageContext;
import tw.edu.nccu.memedetective.ranking.KeywordCounter;

/**
 * Stage 3 圖片重排：FinalScore = (P + λ·K + μ·V + M) × noisePenalty × diversityDecay。
 *
 * <ul>
 *   <li>P = 1 / log₂(baseRank + 1)：保留 API 原始順位當主要錨點。</li>
 *   <li>K：網頁文字證據（來源頁標題、alt、caption、附近文字、檔名）以完整權重總和 9 加權計算（見 {@link EvidenceField}），
 *       避免缺少欄位時縮小分母導致單一標題膨脹；若來源頁抓取失敗或網頁中找不到該圖（未驗證），頁面層級 TITLE 折半計入（×0.5）。</li>
 *   <li>V：Tavily 依圖片內容產生的獨立視覺描述覆蓋率（取代尚未實作的 OCR 分數 O）；
 *       若與網頁既有文字（TITLE／ALT／CAPTION／NEARBY）完全重複則不重複計入 V，避免網頁圖雙重加分。</li>
 *   <li>查詢以「概念」計分（見 {@link QueryTerm}）：w(c) = baseWeight × IDF，IDF = ln(1 + N / df)，
 *       df 為證據含有該概念任一寫法的候選數。候選中都找不到的概念（df = 0）無法區分候選，不放進分母。</li>
 *   <li>coverage(F) = Σ w(c)·level(c, F) / Σ w(c)；level 為 1（主要寫法）、0.5（只有翻譯或同義寫法）或 0。
 *       欄位不存在或讀不到時記為 Missing，不加分。</li>
 *   <li>疑似 logo、頭像、圖示或小圖的候選乘上 noisePenalty（預設 0.25），保留在結果中並標示原因。</li>
 * </ul>
 * 預設係數採 Proposal 3.5 的保守比例（λ = 0.4、μ = 0.6），讓原始順位 P 與視覺描述 V 主導，
 * 避免無來源頁的頂層目標圖因缺少網頁標題而被後排網頁附圖反超。
 */
@Service
public class ImageRanker {
    public static final double DEFAULT_LAMBDA = 0.4;
    public static final double DEFAULT_MU = 0.6;
    public static final double NOISE_PENALTY = 0.25;
    public static final double MEME_SITE_BOOST = 0.25;
    public static final double MEME_TEXT_BOOST = 0.15;
    /** 來源頁抓取失敗或 DOM 找不到該圖時，頁面層級 TITLE 的折衷係數（避免未驗證標題拉高無關附圖）。 */
    static final double UNVERIFIED_TITLE_FACTOR = 0.5;
    /** 首名錨點相似度加分權重（偽相關回饋）：與重排第 1 名高度相似的非雜訊圖給予顯著加分，但絕不反超第 1 名。 */
    public static final double ANCHOR_SIM_WEIGHT = 0.60;
    /** 首名錨點偏離扣分上限：同語系且有文字證據卻與重排第 1 名顯著不符的非雜訊圖給予溫和扣分（上限 -0.25 且最多扣原底分 35%）。 */
    public static final double ANCHOR_PENALTY_WEIGHT = 0.25;
    /** 單張候選因偏離首名被扣除的最大底分比例，避免中後排正常結果被歸零為 0.000。 */
    static final double ANCHOR_PENALTY_MAX_RATIO = 0.35;
    /** 最低加分相似度門檻：達 0.25 以上才給予正向 S 加分。 */
    static final double ANCHOR_SIM_MIN = 0.25;
    /** 偏離扣分相似度上限：低於 0.20 視為與首名目標不符並扣分（0.20～0.25 為中性緩衝帶）。 */
    static final double ANCHOR_PENALTY_MAX = 0.20;
    /** 詞彙餘弦相似度的最小平滑詞數基數：避免 2～3 字的短英文檔名（如 Spider-Man.jpg）因分母過小膨脹相似度。 */
    static final int SIM_TOKEN_SMOOTH_MIN = 6;
    static final int MAX_SOURCE_PAGES = 10;
    /** 來源頁批次抓取的總時間預算（毫秒）：與單頁 4.5 秒上限對齊並留緩衝，避免誤殺稍慢的正常站同時斬斷卡死慢站。 */
    static final long SOURCE_FETCH_BUDGET_MS = 5_000L;
    static final int SMALL_IMAGE_PX = 100;

    /** 網站沒有圖時放的預設圖（例如三立新聞的 DefaultImage.png）：只比對整個檔名，避免誤殺檔名剛好含 default 的梗圖。 */
    private static final Pattern PLACEHOLDER_FILE = Pattern.compile(
            "(?i)(default[_-]?(image|img|pic|photo|thumb|thumbnail)?|placeholder|no[_-]?image|image[_-]?not[_-]?found)\\.(png|jpe?g|gif|webp|svg)");
    private static final Pattern NOISE_URL = Pattern.compile(
            "(?i)(logo|avatar|favicon|sprite|badge|emoji|icon|button|spinner|placeholder|noface|nsfw|spacer|blank|transparent|profile[_-]?(pic|image|photo)|default[_-]?image|contactus|loading\\.gif|/menu\\.(?:png|gif|svg)|/footer/|/layout/img/)");
    /** Know Your Meme 把每個條目的主圖放在 /entries/icons/ 底下，這裡的 icon 不是介面圖示。 */
    private static final Pattern NOT_REALLY_ICON = Pattern.compile("(?i)/entries/icons/");
    private static final Pattern NOISE_TEXT = Pattern.compile("(?i)\\b(logo|avatar|icon|profile picture)\\b|頭像|標誌|圖示|商標");
    /** 廣告／流量統計的追蹤像素：網頁常把它們寫成 1×1 的 img，Tavily 也會把它們當成網頁附圖回傳。 */
    private static final Pattern TRACKER_HOST = Pattern.compile(
            "(^|\\.)(scorecardresearch|doubleclick|google-analytics|googletagmanager|quantserve|"
            + "adsrvr|adnxs|moatads|chartbeat|demdex|omtrdc|bat\\.bing|pixel\\.wp|ads\\.linkedin)\\.|^pixel\\.");
    private static final Pattern TRACKER_PATH = Pattern.compile("(?i)^/(tr|pixel|collect|beacon)(\\.gif)?/?$");
    /** Instagram／Facebook 的圖片網址帶有簽章，oe 參數是十六進位的到期時間（Unix 秒），過期後 CDN 會拒絕回傳圖片。 */
    private static final Pattern SIGNED_CDN_HOST = Pattern.compile("(^|\\.)(cdninstagram\\.com|fbcdn\\.net)$");
    private static final Pattern SIGNED_EXPIRY = Pattern.compile("(?:^|&)oe=([0-9A-Fa-f]{1,12})(?:&|$)");
    private static final Pattern RESIZE_FILL = Pattern.compile("resize:fill:(\\d+):(\\d+)");

    private final HtmlHandler html;
    private final ExecutorService crawlExecutor;

    public ImageRanker(HtmlHandler html) {
        this(html, BackendExecutors.shared());
    }

    @Autowired
    public ImageRanker(HtmlHandler html, BackendExecutors executors) {
        this.html = html;
        this.crawlExecutor = executors.crawlExecutor();
    }

    public ImageRanking rank(ImageSearchResult search, double lambda, double mu) {
        return rank(search, lambda, mu, true);
    }

    public ImageRanking rank(ImageSearchResult search, double lambda, double mu, boolean memeFirst) {
        return rank(search, lambda, mu, memeFirst, false);
    }

    /** Java 修正版（Conservative）：P + 0.5 × min(確認屬於同一張圖的 alt／caption 覆蓋率 T, Tavily 描述覆蓋率 V)；不用 λ、μ、M、雜訊懲罰、多樣性衰減與首名錨點加分。 */
    public ImageRanking rankConservatively(ImageSearchResult search) {
        return rank(search, DEFAULT_LAMBDA, DEFAULT_MU, false, true);
    }

    private ImageRanking rank(ImageSearchResult search, double lambda, double mu, boolean memeFirst,
                              boolean conservative) {
        List<ImageCandidate> candidates = search.candidates();
        Map<String, FetchedPage> pages = fetchSourcePages(candidates);
        int failed = (int) pages.values().stream().filter(p -> !p.ok()).count();

        // 1. 每張圖的證據欄位
        List<Map<EvidenceField, String>> texts = new ArrayList<>();
        List<Map<EvidenceField, String>> missing = new ArrayList<>();
        List<ImageContext> contexts = new ArrayList<>();
        for (ImageCandidate c : candidates) {
            Map<EvidenceField, String> t = new EnumMap<>(EvidenceField.class);
            Map<EvidenceField, String> m = new EnumMap<>(EvidenceField.class);
            collect(c, pages, t, m, contexts);
            texts.add(t);
            missing.add(m);
        }

        // 2. 查詢詞與 IDF（HashMap 記錄 df）
        List<QueryTerm> raw = QueryExpander.expand(search.query());
        int n = candidates.size();
        Map<String, Integer> df = new HashMap<>();
        for (Map<EvidenceField, String> t : texts) {
            String all = KeywordCounter.normalize(String.join(" ", t.values()));
            for (QueryTerm q : raw) {
                if (matchLevel(all, q) > 0) df.merge(q.term(), 1, Integer::sum);
            }
        }
        List<QueryTerm> terms = new ArrayList<>();
        for (QueryTerm q : raw) {
            int d = df.getOrDefault(q.term(), 0);
            terms.add(q.withIdf(d == 0 ? 0 : Math.log(1 + (double) n / d)));
        }
        double weightSum = terms.stream().mapToDouble(QueryTerm::weight).sum();
        boolean hasActiveTopic = terms.stream().anyMatch(t -> !QueryExpander.isGenreTerm(t.term()) && t.weight() > 0);

        // 3. 計分
        final double fullKWeight = EvidenceField.kWeightSum();
        List<RankedImage> scored = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ImageCandidate c = candidates.get(i);
            ImageContext ctx = contexts.get(i);
            List<Evidence> evidence = new ArrayList<>();
            double kSum = 0;
            double v = 0;
            double imageLocalCoverage = 0;
            boolean hitTopic = false;
            for (EvidenceField f : EvidenceField.values()) {
                String text = texts.get(i).get(f);
                if (text == null) {
                    evidence.add(Evidence.missing(f, missing.get(i).getOrDefault(f, "沒有此欄位")));
                    continue;
                }
                String norm = KeywordCounter.normalize(text);
                double hit = 0;
                List<String> matched = new ArrayList<>();
                for (QueryTerm q : terms) {
                    if (q.weight() <= 0) continue;
                    double level = matchLevel(norm, q);
                    if (level == 0) continue;
                    if (!QueryExpander.isGenreTerm(q.term())) hitTopic = true;
                    hit += q.weight() * level;
                    matched.add(level == 1 ? q.term() : q.term() + "（譯）");
                }
                double cov = weightSum == 0 ? 0 : hit / weightSum;
                evidence.add(new Evidence(f, true, text, cov, matched, ""));
                if (f == EvidenceField.ALT || f == EvidenceField.CAPTION) {
                    imageLocalCoverage = Math.max(imageLocalCoverage, cov);
                }
                if (f == EvidenceField.DESCRIPTION) {
                    v = cov;
                } else {
                    double fieldWeight = f.kWeight();
                    if (f == EvidenceField.TITLE && ctx == null) {
                        fieldWeight *= UNVERIFIED_TITLE_FACTOR;
                    }
                    kSum += fieldWeight * cov;
                }
            }
            // 使用完整分母 9（Proposal 3.5）：避免抓頁失敗僅剩 TITLE 時反拿滿分，也縮小無來源頁頂層圖與網頁圖的結構落差
            double k = fullKWeight == 0 ? 0 : kSum / fullKWeight;
            double p = 1.0 / (Math.log(c.apiRank() + 1) / Math.log(2));
            if (conservative) {
                // 修正版沿用固定池驗證過的定義：V 是 Tavily 描述本身的覆蓋率。
                // Domain-Aware 模式會把「與網頁文字完全相同的描述」視為重複而不計 V，這裡仍照原文計算，保持驗證結果可重現。
                double cv = v;
                if (!texts.get(i).containsKey(EvidenceField.DESCRIPTION) && !c.apiDescription().isBlank()) {
                    Evidence desc = descriptionEvidence(c.apiDescription(), terms, weightSum);
                    cv = desc.coverage();
                    // 證據清單照實顯示修正版有計入的描述，而不是 Domain-Aware 模式的「重複不計」
                    evidence.replaceAll(e -> e.field() == EvidenceField.DESCRIPTION ? desc : e);
                }
                // 本機梗圖庫的描述（同名 .txt）是人工為這張圖寫的，本身就確認「是同一張圖」，所以 T 直接採用描述覆蓋率；
                // 否則沒有來源頁的本機圖永遠只剩 P，會被後面的網頁圖反超。固定池與 Stage 6 評估時本機圖庫是空的，不影響那些數字。
                double trusted = c.origin() == ImageCandidate.Origin.LOCAL_LIBRARY ? cv
                        : matchesImageUrl(ctx, c.imageUrl()) ? imageLocalCoverage : 0;
                // 修正版不用其他雜訊規則，只保留「不可能是圖片內容」的規則（頭像產生器、追蹤像素、過期簽章），這類規則沒有誤殺梗圖的風險
                var nonContent = nonContentPenalty(c);
                double score = (p + 0.5 * Math.min(trusted, cv)) * nonContent.factor();
                v = cv;
                scored.add(new RankedImage(c, c.apiRank(), 0, p, trusted, v, 0.0, "", nonContent.factor(), nonContent.reason(), 1.0, score, evidence));
                continue;
            }
            // 主題門檻（Topic-Gated Meme Boost）：僅在 memeFirst 啟用且命中主題時給予 M 加分
            MemeSignal meme = (memeFirst && (!hasActiveTopic || hitTopic)) ? memeSignal(c, texts.get(i), ctx) : new MemeSignal(0, "");
            tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty noise = noisePenalty(c, texts.get(i), ctx, memeFirst, search.query());
            double penalty = noise.factor();
            double fin = (p + lambda * k + mu * v + meme.boost()) * penalty;
            scored.add(new RankedImage(c, c.apiRank(), 0, p, k, v, meme.boost(), meme.reason(), penalty, noise.reason(), 1.0, fin, evidence));
        }

        // 4. 依初始分數排序並先套用「首名錨點相似度雙向調整 S」（Top-1 Pseudo-Relevance Feedback）：
        //    以重排第 1 名為心理目標錨點，相似的非雜訊候選加分（+S，絕不反超第 1 名），同語系顯著偏離者溫和扣分（-S）
        scored.sort(Comparator.comparingDouble(RankedImage::finalScore).reversed()
                .thenComparingInt(RankedImage::baseRank));
        // 修正版不使用首名錨點 S（維持固定池驗證過的公式）
        List<RankedImage> anchored = conservative ? scored : applyTop1AnchorBoost(scored);

        // 5. 再套用「同來源頁多樣性衰減」（避免單一網頁洗版 Top-5，且確保同一來源頁分數最高者恆享 decay = 1.00 不倒掛）
        Map<String, Integer> pageSeen = new HashMap<>();
        List<RankedImage> diversified = new ArrayList<>(anchored.size());
        for (RankedImage r : anchored) {
            double decay = 1.0;
            if (!conservative && r.candidate().hasSource()) {
                String srcKey = tw.edu.nccu.memedetective.ranking.SiteExplorer.normalize(r.candidate().sourcePageUrl());
                int nth = pageSeen.merge(srcKey, 1, Integer::sum);
                if (nth == 2) decay = 0.85;
                else if (nth == 3) decay = 0.72;
                else if (nth >= 4) decay = 0.62;
            }
            if (decay < 1.0) {
                diversified.add(new RankedImage(r.candidate(), r.baseRank(), 0, r.p(), r.k(), r.v(),
                        r.memeBoost(), r.memeReason(), r.noisePenalty(), r.noiseReason(), decay,
                        r.finalScore() * decay, r.evidence(), r.anchorBoost(), r.anchorSimilarity()));
            } else {
                diversified.add(r);
            }
        }
        if (diversified.size() > 1) {
            RankedImage first = diversified.get(0);
            List<RankedImage> tail = new ArrayList<>(diversified.subList(1, diversified.size()));
            tail.sort(Comparator.comparingDouble(RankedImage::finalScore).reversed()
                    .thenComparingInt(RankedImage::baseRank));
            diversified = new ArrayList<>(diversified.size());
            diversified.add(first);
            diversified.addAll(tail);
        }

        List<RankedImage> ranked = new ArrayList<>(diversified.size());
        for (int i = 0; i < diversified.size(); i++) {
            RankedImage r = diversified.get(i);
            ranked.add(new RankedImage(r.candidate(), r.baseRank(), i + 1, r.p(), r.k(), r.v(),
                    r.memeBoost(), r.memeReason(), r.noisePenalty(), r.noiseReason(), r.diversityDecay(),
                    r.finalScore(), r.evidence(), r.anchorBoost(), r.anchorSimilarity()));
        }
        int fetched = pages.size() - failed;
        return new ImageRanking(search.query(), terms, lambda, mu, NOISE_PENALTY, fetched, failed, ranked);
    }

    private static final Pattern SIM_WORD = Pattern.compile(
            "[\\p{IsLatin}][\\p{IsLatin}0-9']{1,}|[\\p{IsCyrillic}]{2,}|[\\p{IsHangul}]{2,}|[\\p{IsHiragana}\\p{IsKatakana}ー]{2,}");
    private static final Pattern SIM_HAN = Pattern.compile("\\p{IsHan}{2,}");
    private static final String SIM_HAN_EDGE = "的了是在和與也就都而及或之這那一不有為被把讓給從對很又";
    private static final Set<String> SIM_STOPWORDS = Set.of(
            "the", "and", "for", "are", "was", "were", "but", "not", "you", "your", "with", "this", "that", "these",
            "those", "from", "have", "has", "had", "into", "out", "over", "its", "his", "her", "their", "they",
            "them", "one", "two", "also", "just", "only", "very", "like", "been", "being", "each", "other", "such",
            "known", "shows", "showing", "image", "images", "photo", "picture", "jpg", "jpeg", "png", "webp", "gif",
            "in", "on", "at", "to", "of", "by", "an", "as", "it", "be", "or", "if", "is", "no", "so", "up");

    private record SimilarityProfile(Set<String> tokens, boolean titleOnly, int latinCount, int nonLatinCount) {
        boolean isEmpty() {
            return tokens.isEmpty();
        }

        boolean isPrimarilyLatin() {
            return latinCount >= 2 && latinCount > nonLatinCount * 2;
        }

        boolean isPrimarilyNonLatin() {
            return nonLatinCount >= 2 && nonLatinCount > latinCount * 2;
        }
    }

    /**
     * 以重排第 1 名為目標錨點，對後續有文字證據的非雜訊候選進行雙向相似度調整 S：
     * {@code FinalScore = (P + λ·K + μ·V + M + S) × noisePenalty × diversityDecay}。
     * <ul>
     *   <li>相似度 &ge; {@link #ANCHOR_SIM_MIN}（0.25）：給予正向加分（最高 {@code +0.60 × sim}），並嚴格守住第 1 名不被反超。</li>
     *   <li>同語系且相似度 &lt; {@link #ANCHOR_PENALTY_MAX}（0.20）：視為與首名目標不符，依偏離程度給予溫和扣分
     *       （上限 {@code -0.25} 且最多不超過原底分 35%，避免中後排被扣成 0.000）。</li>
     *   <li>跨語系無法直接比對（如英文首名對中文候選）、位於 0.20～0.25 中性區、雜訊圖、或完全無文字證據（Missing）者不扣分。</li>
     * </ul>
     */
    private static List<RankedImage> applyTop1AnchorBoost(List<RankedImage> sorted) {
        if (sorted.size() < 2) return sorted;
        RankedImage anchor = sorted.get(0);
        if (anchor.isNoise()) return sorted;
        SimilarityProfile anchorProfile = extractSimilarityProfile(anchor);
        Set<String> anchorConcepts = extractMatchedConcepts(anchor);
        if (anchorProfile.isEmpty() && anchorConcepts.isEmpty()) return sorted;

        double anchorScore = anchor.finalScore();
        List<RankedImage> out = new ArrayList<>(sorted.size());
        out.add(anchor);
        boolean anyAdjusted = false;

        for (int i = 1; i < sorted.size(); i++) {
            RankedImage r = sorted.get(i);
            if (r.isNoise()) {
                out.add(r);
                continue;
            }
            double mult = r.noisePenalty() * r.diversityDecay();
            if (mult <= 0) {
                out.add(r);
                continue;
            }
            SimilarityProfile candProfile = extractSimilarityProfile(r);
            Set<String> candConcepts = extractMatchedConcepts(r);
            // 完全缺乏可讀文字證據（Missing）時不盲目扣分也不加分
            if (candProfile.isEmpty() && candConcepts.isEmpty()) {
                out.add(r);
                continue;
            }
            boolean crossScript = isCrossScript(anchorProfile, candProfile);
            double sim = computeAnchorSimilarity(anchorProfile, anchorConcepts, candProfile, candConcepts, crossScript);
            if (Double.isNaN(sim)) {
                out.add(r);
                continue;
            }
            double adjustment = 0.0;
            if (sim >= ANCHOR_SIM_MIN) {
                double rawBoost = ANCHOR_SIM_WEIGHT * sim;
                // 嚴格守住第 1 名不被反超，並留出微小安全緩衝
                double maxFinal = Math.max(r.finalScore(), anchorScore - 0.001);
                double maxBoost = (maxFinal - r.finalScore()) / mult;
                adjustment = Math.min(rawBoost, maxBoost);
                if (adjustment <= 1e-6) adjustment = 0.0;
            } else if (!crossScript && sim < ANCHOR_PENALTY_MAX) {
                // 僅在同語系可比對時才扣分，並限制扣分幅度不超過原底分 35%，避免整批結果歸零
                double baseSum = r.finalScore() / mult;
                double maxPenalty = Math.min(ANCHOR_PENALTY_WEIGHT, baseSum * ANCHOR_PENALTY_MAX_RATIO);
                double rawPenalty = -maxPenalty * (1.0 - sim / ANCHOR_PENALTY_MAX);
                adjustment = Math.max(-baseSum, rawPenalty);
                if (adjustment >= -1e-6) adjustment = 0.0;
            }
            if (adjustment == 0.0) {
                out.add(r);
                continue;
            }
            anyAdjusted = true;
            double newFinal = r.finalScore() + adjustment * mult;
            out.add(new RankedImage(r.candidate(), r.baseRank(), 0, r.p(), r.k(), r.v(),
                    r.memeBoost(), r.memeReason(), r.noisePenalty(), r.noiseReason(), r.diversityDecay(),
                    newFinal, r.evidence(), adjustment, sim));
        }
        if (!anyAdjusted) return sorted;
        // 保持第 1 名固定不動，僅重排 #2..N
        List<RankedImage> tail = new ArrayList<>(out.subList(1, out.size()));
        tail.sort(Comparator.comparingDouble(RankedImage::finalScore).reversed()
                .thenComparingInt(RankedImage::baseRank));
        List<RankedImage> merged = new ArrayList<>(out.size());
        merged.add(anchor);
        merged.addAll(tail);
        return merged;
    }

    private static boolean isCrossScript(SimilarityProfile a, SimilarityProfile b) {
        return (a.isPrimarilyNonLatin() && b.isPrimarilyLatin())
                || (a.isPrimarilyLatin() && b.isPrimarilyNonLatin());
    }

    static double computeAnchorSimilarity(SimilarityProfile anchorProfile, Set<String> anchorConcepts,
                                          SimilarityProfile candProfile, Set<String> candConcepts,
                                          boolean crossScript) {
        double sim;
        if (crossScript) {
            // 跨語系配對（如英文首名 vs 中文網頁圖）：字詞無法直接重疊；僅在雙方有共同查詢概念時才給予概念相似度，否則視為不可比（NaN）
            if (anchorConcepts.isEmpty() || candConcepts.isEmpty()) {
                return Double.NaN;
            }
            sim = 0.50 * cosineOverlap(anchorConcepts, candConcepts);
        } else {
            double tokenSim = tokenCosineOverlap(anchorProfile.tokens(), candProfile.tokens());
            if (anchorConcepts.isEmpty()) {
                sim = tokenSim;
            } else {
                double conceptSim = cosineOverlap(anchorConcepts, candConcepts);
                sim = 0.80 * tokenSim + 0.20 * conceptSim;
            }
        }
        // 僅靠未驗證的網頁層級 TITLE（無圖片本身 alt/caption/nearby/filename/description）時相似度折半，避免側邊欄頭像搭便車
        if (candProfile.titleOnly()) {
            sim *= UNVERIFIED_TITLE_FACTOR;
        }
        return sim;
    }

    private static SimilarityProfile extractSimilarityProfile(RankedImage r) {
        StringBuilder sb = new StringBuilder();
        boolean hasImageLocal = false;
        String titleText = null;
        for (Evidence e : r.evidence()) {
            if (!e.present() || e.text().isBlank()) continue;
            if (e.field() == EvidenceField.TITLE) {
                titleText = e.text();
            } else {
                sb.append(e.text()).append(' ');
                hasImageLocal = true;
            }
        }
        boolean titleOnly = false;
        if (!hasImageLocal && !r.candidate().apiDescription().isBlank()) {
            sb.append(r.candidate().apiDescription());
            hasImageLocal = true;
        }
        if (!hasImageLocal && titleText != null) {
            sb.append(titleText);
            titleOnly = true;
        }
        if (sb.isEmpty()) return new SimilarityProfile(Set.of(), false, 0, 0);
        String norm = KeywordCounter.foldTradToSimp(
                KeywordCounter.kanaToHiragana(KeywordCounter.foldDiacritics(sb.toString())));
        Set<String> tokens = new LinkedHashSet<>();
        int latinCount = 0;
        int nonLatinCount = 0;
        Matcher wm = SIM_WORD.matcher(norm);
        while (wm.find()) {
            String w = wm.group();
            if (!SIM_STOPWORDS.contains(w) && !w.matches("\\d+")) {
                if (tokens.add(w)) {
                    if (Character.UnicodeScript.of(w.codePointAt(0)) == Character.UnicodeScript.LATIN) {
                        latinCount++;
                    } else {
                        nonLatinCount++;
                    }
                }
            }
        }
        Matcher hm = SIM_HAN.matcher(norm);
        while (hm.find()) {
            String run = hm.group();
            for (int i = 0; i + 2 <= run.length(); i++) {
                char c0 = run.charAt(i), c1 = run.charAt(i + 1);
                if (SIM_HAN_EDGE.indexOf(c0) >= 0 || SIM_HAN_EDGE.indexOf(c1) >= 0) continue;
                if (tokens.add(run.substring(i, i + 2))) {
                    nonLatinCount++;
                }
            }
        }
        return new SimilarityProfile(tokens, titleOnly, latinCount, nonLatinCount);
    }

    private static Set<String> extractMatchedConcepts(RankedImage r) {
        Set<String> topic = new LinkedHashSet<>();
        Set<String> all = new LinkedHashSet<>();
        for (Evidence e : r.evidence()) {
            if (!e.present()) continue;
            for (String m : e.matchedTerms()) {
                String clean = m.endsWith("（譯）") ? m.substring(0, m.length() - 3) : m;
                if (clean.isEmpty()) continue;
                all.add(clean);
                if (!QueryExpander.isGenreTerm(clean)) {
                    topic.add(clean);
                }
            }
        }
        return topic.isEmpty() ? all : topic;
    }

    private static double tokenCosineOverlap(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> smaller = a.size() <= b.size() ? a : b;
        Set<String> larger = a.size() <= b.size() ? b : a;
        int inter = 0;
        for (String s : smaller) {
            if (larger.contains(s)) inter++;
        }
        if (inter == 0) return 0.0;
        double denom = Math.sqrt((double) Math.max(a.size(), SIM_TOKEN_SMOOTH_MIN)
                * Math.max(b.size(), SIM_TOKEN_SMOOTH_MIN));
        return inter / denom;
    }

    private static double cosineOverlap(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        Set<String> smaller = a.size() <= b.size() ? a : b;
        Set<String> larger = a.size() <= b.size() ? b : a;
        int inter = 0;
        for (String s : smaller) {
            if (larger.contains(s)) inter++;
        }
        if (inter == 0) return 0.0;
        return inter / Math.sqrt((double) a.size() * b.size());
    }

    private static Evidence descriptionEvidence(String text, List<QueryTerm> terms, double weightSum) {
        String norm = KeywordCounter.normalize(text);
        double hit = 0;
        List<String> matched = new ArrayList<>();
        for (QueryTerm q : terms) {
            if (q.weight() <= 0) continue;
            double level = matchLevel(norm, q);
            if (level == 0) continue;
            hit += q.weight() * level;
            matched.add(level == 1 ? q.term() : q.term() + "（譯）");
        }
        return new Evidence(EvidenceField.DESCRIPTION, true, text, weightSum == 0 ? 0 : hit / weightSum, matched, "");
    }

    private static boolean matchesImageUrl(ImageContext context, String url) {
        if (context == null) return false;
        String key = ImageCandidate.normalize(url);
        return ImageCandidate.normalize(context.src()).equals(key)
                || context.extraSrcs().stream().anyMatch(src -> ImageCandidate.normalize(src).equals(key));
    }

    private static final Pattern ASCII_ALPHA = Pattern.compile("[a-z]{3,}");

    /**
     * 概念命中程度：
     * <ul>
     *   <li>主要寫法完全命中 → 1.0</li>
     *   <li>字典翻譯／跨語系橋接變體，或自動語言學變體（去重音、平片假名互通、英文輕量單複數）命中 → 0.5</li>
     *   <li>都沒有 → 0</li>
     * </ul>
     */
    static double matchLevel(String normalizedText, QueryTerm q) {
        if (KeywordCounter.countNormalized(normalizedText, q.term()) > 0) return 1;
        for (String v : q.variants()) {
            if (KeywordCounter.countNormalized(normalizedText, v) > 0) return QueryExpander.EXPANSION_WEIGHT;
        }
        // 1. 拉丁重音折疊（Pokémon ↔ pokemon、drôle ↔ drole、niño ↔ nino、mème ↔ meme）
        String foldedTerm = KeywordCounter.foldDiacritics(q.term());
        if (!foldedTerm.isEmpty()) {
            String foldedText = KeywordCounter.foldDiacritics(normalizedText);
            if ((!foldedTerm.equals(q.term()) || !foldedText.equals(normalizedText))
                    && KeywordCounter.countNormalized(foldedText, foldedTerm) > 0) {
                return QueryExpander.EXPANSION_WEIGHT;
            }
        }
        // 2. 日文平片假名互通（ねこ ↔ ネコ）
        if (tw.edu.nccu.memedetective.ranking.SitePolicy.HAS_KANA.matcher(q.term()).find()) {
            String hiraTerm = KeywordCounter.kanaToHiragana(q.term());
            String hiraText = KeywordCounter.kanaToHiragana(normalizedText);
            if (KeywordCounter.countNormalized(hiraText, hiraTerm) > 0) return QueryExpander.EXPANSION_WEIGHT;
        }
        // 3. 中文繁簡字形互通（清明上河圖 ↔ 清明上河图、熊貓頭 ↔ 熊猫头、白貓 ↔ 白猫）
        if (tw.edu.nccu.memedetective.ranking.SitePolicy.HAS_HAN.matcher(q.term()).find()) {
            String simpTerm = KeywordCounter.foldTradToSimp(q.term());
            String simpText = KeywordCounter.foldTradToSimp(normalizedText);
            if ((!simpTerm.equals(q.term()) || !simpText.equals(normalizedText))
                    && KeywordCounter.countNormalized(simpText, simpTerm) > 0) {
                return QueryExpander.EXPANSION_WEIGHT;
            }
        }
        // 4. 英文輕量單複數變體（cats ↔ cat、memes ↔ meme、stories ↔ story）
        for (String inflected : englishInflections(q.term())) {
            if (KeywordCounter.countNormalized(normalizedText, inflected) > 0) return QueryExpander.EXPANSION_WEIGHT;
        }
        return 0;
    }

    private static List<String> englishInflections(String term) {
        if (term == null || !ASCII_ALPHA.matcher(term).matches()) return List.of();
        List<String> out = new ArrayList<>(2);
        if (term.length() >= 5 && term.endsWith("ies")) {
            out.add(term.substring(0, term.length() - 3) + "y");
        } else if (term.length() >= 4 && term.endsWith("es")
                && (term.endsWith("shes") || term.endsWith("ches") || term.endsWith("xes") || term.endsWith("zes") || term.endsWith("sses"))) {
            out.add(term.substring(0, term.length() - 2));
        } else if (term.length() >= 4 && term.endsWith("s") && !term.endsWith("ss") && !term.endsWith("us") && !term.endsWith("is")) {
            out.add(term.substring(0, term.length() - 1));
        } else if (term.length() >= 4 && term.endsWith("y") && "aeiou".indexOf(term.charAt(term.length() - 2)) < 0) {
            out.add(term.substring(0, term.length() - 1) + "ies");
        } else if (term.endsWith("s") || term.endsWith("x") || term.endsWith("z") || term.endsWith("ch") || term.endsWith("sh")) {
            out.add(term + "es");
        } else {
            out.add(term + "s");
        }
        return out;
    }

    private void collect(ImageCandidate c, Map<String, FetchedPage> pages, Map<EvidenceField, String> t,
                         Map<EvidenceField, String> m, List<ImageContext> contexts) {
        boolean local = c.origin() == ImageCandidate.Origin.LOCAL_LIBRARY;
        String file = filenameText(c.imageUrl());
        if (!file.isEmpty()) t.put(EvidenceField.FILENAME, file);
        else m.put(EvidenceField.FILENAME, "網址沒有可讀的檔名");

        ImageContext ctx = null;
        if (!c.hasSource()) {
            for (EvidenceField f : List.of(EvidenceField.TITLE, EvidenceField.ALT, EvidenceField.CAPTION, EvidenceField.NEARBY)) {
                m.put(f, local ? "本機圖片，沒有來源網頁" : "沒有來源頁");
            }
        } else {
            if (!c.sourceTitle().isBlank()) t.put(EvidenceField.TITLE, c.sourceTitle());
            else m.put(EvidenceField.TITLE, "來源頁沒有標題");
            FetchedPage page = pages.get(c.sourcePageUrl());
            String reason = null;
            if (page == null) reason = "來源頁超過抓取上限";
            else if (!page.ok()) reason = "來源頁抓取失敗：" + page.status().label();
            else {
                ctx = findImage(page.images(), c.imageUrl());
                if (ctx == null) reason = "來源頁中找不到這張圖";
            }
            if (reason != null) {
                for (EvidenceField f : List.of(EvidenceField.ALT, EvidenceField.CAPTION, EvidenceField.NEARBY)) m.put(f, reason);
            } else {
                putOrMissing(t, m, EvidenceField.ALT, ctx.alt().isEmpty() ? ctx.title() : ctx.alt(), "網頁上沒有 alt");
                putOrMissing(t, m, EvidenceField.CAPTION, ctx.caption(), "網頁上沒有 caption");
                putOrMissing(t, m, EvidenceField.NEARBY, ctx.nearby(), "圖片附近沒有文字");
            }
        }
        // Tavily 對網頁附圖常直接回傳 alt／title 原文；若與已納入 K 的網頁欄位完全相同，不再重複計入視覺描述 V
        if (c.apiDescription().isBlank()) {
            m.put(EvidenceField.DESCRIPTION, local ? "本機梗圖庫沒有描述檔" : "Tavily 未提供描述");
        } else {
            EvidenceField dup = duplicateWebField(c.apiDescription(), t);
            if (dup != null) {
                m.put(EvidenceField.DESCRIPTION, "與網頁文字（" + dup.label() + "）重複，不重複計入 V");
            } else {
                t.put(EvidenceField.DESCRIPTION, c.apiDescription());
            }
        }
        contexts.add(ctx);
    }

    private static EvidenceField duplicateWebField(String description, Map<EvidenceField, String> t) {
        String normDesc = KeywordCounter.normalize(description);
        if (normDesc.isEmpty()) return null;
        for (EvidenceField f : List.of(EvidenceField.TITLE, EvidenceField.ALT, EvidenceField.CAPTION, EvidenceField.NEARBY)) {
            String web = t.get(f);
            if (web != null && normDesc.equals(KeywordCounter.normalize(web))) return f;
        }
        return null;
    }

    private static void putOrMissing(Map<EvidenceField, String> t, Map<EvidenceField, String> m,
                                     EvidenceField f, String value, String reason) {
        if (value == null || value.isBlank()) m.put(f, reason);
        else t.put(f, value);
    }

    /** 先比對完整網址（含 srcset / data-src 備用網址）；找不到時比對檔名（同一張圖常經過不同 CDN 或尺寸參數）。 */
    static ImageContext findImage(List<ImageContext> images, String imageUrl) {
        String key = ImageCandidate.normalize(imageUrl);
        for (ImageContext ic : images) {
            if (ImageCandidate.normalize(ic.src()).equals(key)) return ic;
            for (String extra : ic.extraSrcs()) {
                if (ImageCandidate.normalize(extra).equals(key)) return ic;
            }
        }
        String name = lastSegment(imageUrl);
        if (name.length() < 8) return null;
        for (ImageContext ic : images) {
            if (lastSegment(ic.src()).equals(name)) return ic;
            for (String extra : ic.extraSrcs()) {
                if (lastSegment(extra).equals(name)) return ic;
            }
        }
        return null;
    }

    static String noiseReason(ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx) {
        return noisePenalty(c, texts, ctx).reason();
    }

    /**
     * 分級雜訊／非梗圖降權：
     * <ul>
     *   <li>介面圖示／logo／小圖／浮水印圖庫／字典翻譯維基百科／極端橫幅：×0.25</li>
     *   <li>小說／書城／章節封面（且無梗圖特徵）：×0.35</li>
     *   <li>新聞媒體配圖（且無梗圖特徵）：×0.45</li>
     *   <li>影片平台縮圖（且無梗圖特徵）：×0.65（溫和降權，保留實況／迷因截圖的彈性）</li>
     * </ul>
     */
    static tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty noisePenalty(
            ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx) {
        return noisePenalty(c, texts, ctx, true, "");
    }

    static tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty noisePenalty(
            ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx, boolean memeFirst) {
        return noisePenalty(c, texts, ctx, memeFirst, "");
    }

    /**
     * @param query 使用者查詢；網址裡的雜訊字（如 button、emoji）若正是查詢要找的東西，就不當成介面圖示。
     *              例：查「two buttons meme」時，two-buttons-meme-template.webp 不是按鈕圖示（eval c09）。
     */
    static tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty noisePenalty(
            ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx, boolean memeFirst, String query) {
        String queryLower = query == null ? "" : query.toLowerCase(Locale.ROOT);
        var nonContent = nonContentPenalty(c);
        if (nonContent.applied()) return nonContent;
        var none = tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty.NONE;
        String path;
        try {
            URI u = URI.create(c.imageUrl());
            path = u.getPath() == null ? "" : u.getPath();
        } catch (IllegalArgumentException e) {
            path = "";
        }
        Matcher url = NOISE_URL.matcher(path);
        while (url.find()) {
            if (url.group(1).equalsIgnoreCase("icon") && NOT_REALLY_ICON.matcher(path).find()) continue;
            if (queryLower.contains(url.group(1).toLowerCase(Locale.ROOT))) continue;
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    NOISE_PENALTY, "網址含「" + url.group(1) + "」，疑似 logo／頭像／圖示／佔位圖");
        }
        if (path.toLowerCase(Locale.ROOT).endsWith(".svg")) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(NOISE_PENALTY, "SVG 向量圖，多為介面圖示");
        }
        Matcher fill = RESIZE_FILL.matcher(c.imageUrl());
        if (fill.find() && Math.max(Integer.parseInt(fill.group(1)), Integer.parseInt(fill.group(2))) <= SMALL_IMAGE_PX) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    NOISE_PENALTY, "網址指定縮成 " + fill.group(1) + "×" + fill.group(2) + " 的小圖");
        }
        for (EvidenceField f : List.of(EvidenceField.DESCRIPTION, EvidenceField.ALT)) {
            String text = texts.get(f);
            if (text == null && f == EvidenceField.DESCRIPTION && !c.apiDescription().isBlank()) {
                text = c.apiDescription();
            }
            if (text == null) continue;
            Matcher tm = NOISE_TEXT.matcher(text);
            if (tm.find()) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        NOISE_PENALTY, EvidenceField.valueOf(f.name()).label() + "提到「" + tm.group() + "」，疑似 logo／頭像");
            }
        }
        if (ctx != null && ctx.width() > 0 && ctx.height() > 0 && Math.max(ctx.width(), ctx.height()) <= SMALL_IMAGE_PX) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    NOISE_PENALTY, "網頁標示尺寸 " + ctx.width() + "×" + ctx.height() + "，是小圖");
        }
        if (ctx != null && ctx.width() > 0 && ctx.height() > 0) {
            int big = Math.max(ctx.width(), ctx.height()), small = Math.min(ctx.width(), ctx.height());
            if (big >= 200 && (double) big / small > 3.2) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        NOISE_PENALTY, "長寬比過極端（" + ctx.width() + "×" + ctx.height() + "，疑似橫幅／廣告）");
            }
        }
        if (!memeFirst) return none;
        String stockHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                tw.edu.nccu.memedetective.ranking.SitePolicy.STOCK_PHOTO_HOSTS, c.imageUrl(), c.sourcePageUrl());
        if (stockHost != null) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(NOISE_PENALTY, "商業浮水印圖庫（" + stockHost + "），非梗圖");
        }
        String dictHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                tw.edu.nccu.memedetective.ranking.SitePolicy.DICTIONARY_HOSTS, c.sourcePageUrl(), c.imageUrl());
        if (dictHost != null) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(NOISE_PENALTY, "翻譯／字典／百科／人物資料庫網站（" + dictHost + "），非梗圖");
        }
        String shopHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                tw.edu.nccu.memedetective.ranking.SitePolicy.SHOP_CLIPART_HOSTS, c.sourcePageUrl(), c.imageUrl());
        if (shopHost != null) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    tw.edu.nccu.memedetective.ranking.SitePolicy.SHOP_CLIPART_PENALTY, "電商／素材／AI 提示詞網站（" + shopHost + "），非原始梗圖");
        }
        boolean hasMemeText = false;
        for (EvidenceField f : List.of(EvidenceField.TITLE, EvidenceField.DESCRIPTION, EvidenceField.ALT, EvidenceField.FILENAME)) {
            String text = texts.get(f);
            if (text != null && tw.edu.nccu.memedetective.ranking.SitePolicy.MEME_FEATURE_TEXT.matcher(text).find()) {
                hasMemeText = true;
                break;
            }
        }
        for (EvidenceField f : List.of(EvidenceField.TITLE, EvidenceField.DESCRIPTION, EvidenceField.ALT)) {
            String text = texts.get(f);
            if (text == null) continue;
            Matcher dm = tw.edu.nccu.memedetective.ranking.SitePolicy.DICTIONARY_TEXT.matcher(text);
            if (dm.find() && !hasMemeText) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        NOISE_PENALTY, f.label() + "含「" + dm.group() + "」，疑似字典／翻譯／百科而非梗圖");
            }
        }
        if (!hasMemeText) {
            String novelHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                    tw.edu.nccu.memedetective.ranking.SitePolicy.NOVEL_HOSTS, c.sourcePageUrl(), c.imageUrl());
            if (novelHost != null) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        tw.edu.nccu.memedetective.ranking.SitePolicy.NOVEL_PENALTY, "小說／書城網站（" + novelHost + "），非梗圖");
            }
            for (EvidenceField f : List.of(EvidenceField.TITLE, EvidenceField.DESCRIPTION, EvidenceField.ALT)) {
                String text = texts.get(f);
                if (text == null) continue;
                Matcher nm = tw.edu.nccu.memedetective.ranking.SitePolicy.NOVEL_TEXT.matcher(text);
                if (nm.find()) {
                    return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                            tw.edu.nccu.memedetective.ranking.SitePolicy.NOVEL_PENALTY, f.label() + "含「" + nm.group() + "」，疑似小說／書城而非梗圖");
                }
            }
            // 只有「來源頁是新聞報導」才算新聞配圖；圖片剛好放在新聞網站的 CDN 不代表它是新聞照片。
            // eval c06：Tavily 頂層圖片 media.nownews.com/... 就是黑人問號原圖（沒有來源頁），
            // 原本只憑圖片網域 ×0.45，從第 1 名掉到第 46 名。
            String newsHost = c.hasSource() ? tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                    tw.edu.nccu.memedetective.ranking.SitePolicy.NEWS_HOSTS, c.sourcePageUrl()) : null;
            if (newsHost != null) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        tw.edu.nccu.memedetective.ranking.SitePolicy.NEWS_PENALTY, "新聞媒體配圖（" + newsHost + "），非梗圖");
            }
            String videoHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                    tw.edu.nccu.memedetective.ranking.SitePolicy.VIDEO_HOSTS, c.imageUrl(), c.sourcePageUrl());
            if (videoHost != null) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        tw.edu.nccu.memedetective.ranking.SitePolicy.VIDEO_PENALTY, "影片平台縮圖（" + videoHost + "），溫和降權讓純梗圖優先");
            }
        }
        return none;
    }

    /**
     * 「不可能是圖片內容」的雜訊（兩種排序模式共用、只在這裡判斷一次）：
     * 自動產生的頭像（PR #9）、廣告追蹤像素與簽章已過期的 Instagram／Facebook 圖片（PR #10）。
     * 這些規則只看網址本身，不會誤殺真正的梗圖，所以修正版也採用；其他依網域或文字推測的雜訊規則只用在 Domain-Aware 模式。
     */
    static tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty nonContentPenalty(ImageCandidate c) {
        String avatarHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                tw.edu.nccu.memedetective.ranking.SitePolicy.AVATAR_GENERATOR_HOSTS, c.imageUrl());
        if (avatarHost != null) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(NOISE_PENALTY, "自動產生的頭像（" + avatarHost + "），不是梗圖");
        }
        String host = "", path = "", urlQuery = "";
        try {
            URI u = URI.create(c.imageUrl());
            host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            path = u.getPath() == null ? "" : u.getPath();
            urlQuery = u.getRawQuery() == null ? "" : u.getRawQuery();
        } catch (IllegalArgumentException e) {
            return tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty.NONE;
        }
        if (TRACKER_HOST.matcher(host).find() || TRACKER_PATH.matcher(path).find()) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    NOISE_PENALTY, "追蹤像素／廣告統計網址（" + host + "），不是圖片");
        }
        String file = path.substring(path.lastIndexOf('/') + 1);
        if (PLACEHOLDER_FILE.matcher(file).matches()) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    NOISE_PENALTY, "網站預設／佔位圖（" + file + "），不是圖片內容");
        }
        if (SIGNED_CDN_HOST.matcher(host).find()) {
            Matcher oe = SIGNED_EXPIRY.matcher(urlQuery);
            if (oe.find() && Long.parseLong(oe.group(1), 16) * 1000 < System.currentTimeMillis()) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        NOISE_PENALTY, "Instagram／Facebook 圖片網址的簽章已過期（oe 參數），圖片無法顯示");
            }
        }
        return tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty.NONE;
    }

    /** 梗圖優先加權信號：來自已知梗圖專門站（+0.25）或文字含梗圖特徵（+0.15）。 */
    record MemeSignal(double boost, String reason) {}

    static MemeSignal memeSignal(ImageCandidate c, Map<EvidenceField, String> texts) {
        return memeSignal(c, texts, null);
    }

    static MemeSignal memeSignal(ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx) {
        double boost = 0;
        List<String> reasons = new ArrayList<>();
        // 圖片本身託管於梗圖專門站一律認列；來源頁網域則需確實於網頁 DOM 找到該圖，避免站上追蹤像素或第三方廣告誤拿加分
        String memeHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                tw.edu.nccu.memedetective.ranking.SitePolicy.MEME_HOSTS,
                ctx != null ? new String[] {c.sourcePageUrl(), c.imageUrl()} : new String[] {c.imageUrl()});
        if (memeHost != null) {
            boost += MEME_SITE_BOOST;
            reasons.add("梗圖專門站 " + memeHost);
        }
        // 未在來源頁 DOM 驗證圖片時，不單憑頁面標題發放梗圖文字加分
        List<EvidenceField> textFields = ctx != null
                ? List.of(EvidenceField.DESCRIPTION, EvidenceField.TITLE, EvidenceField.ALT, EvidenceField.FILENAME)
                : List.of(EvidenceField.DESCRIPTION, EvidenceField.ALT, EvidenceField.FILENAME);
        for (EvidenceField f : textFields) {
            String text = texts.get(f);
            if (text == null) continue;
            Matcher m = tw.edu.nccu.memedetective.ranking.SitePolicy.MEME_FEATURE_TEXT.matcher(text);
            if (m.find()) {
                boost += MEME_TEXT_BOOST;
                String label = f == EvidenceField.DESCRIPTION && c.origin() == ImageCandidate.Origin.LOCAL_LIBRARY
                        ? "本機梗圖庫描述" : f.label();
                reasons.add(label + "含梗圖特徵「" + m.group() + "」");
                break;
            }
        }
        return new MemeSignal(boost, String.join("；", reasons));
    }

    /**
     * 若使用者查詢不含「梗圖／meme」等字眼，產生一組梗圖補強查詢供雙查詢 RRF 召回；
     * 若原查詢已含梗圖字眼則回傳空字串，避免多耗一次 API 額度。
     */
    public static String memeQueryFor(String query) {
        return tw.edu.nccu.memedetective.ranking.SitePolicy.memeQueryFor(query);
    }

    /**
     * 雙查詢 RRF（Reciprocal Rank Fusion）合併原查詢與梗圖補強查詢的候選池：
     * score = 0.75/(10 + origRank) + 1.6/(10 + memeRank)，讓梗圖查詢的候選顯著主導前排。
     */
    public static ImageSearchResult fuseRrf(String query, ImageSearchResult original, ImageSearchResult memeResult) {
        if (memeResult == null || memeResult.candidates().isEmpty()) return original;
        if (original == null || original.candidates().isEmpty()) return memeResult;
        Map<String, ImageCandidate> bestByImg = new java.util.LinkedHashMap<>();
        Map<String, Double> rrf = new HashMap<>();
        final int k = 10;
        for (ImageCandidate c : memeResult.candidates()) {
            String key = ImageCandidate.normalize(c.imageUrl());
            bestByImg.putIfAbsent(key, c);
            rrf.merge(key, 1.6 / (k + c.apiRank()), Double::sum);
        }
        for (ImageCandidate c : original.candidates()) {
            String key = ImageCandidate.normalize(c.imageUrl());
            bestByImg.merge(key, c, (prev, cur) -> (!prev.hasSource() && cur.hasSource())
                    || (prev.apiDescription().isBlank() && !cur.apiDescription().isBlank()) ? cur : prev);
            rrf.merge(key, 0.75 / (k + c.apiRank()), Double::sum);
        }
        List<String> keys = new ArrayList<>(bestByImg.keySet());
        keys.sort((a, b) -> Double.compare(rrf.getOrDefault(b, 0.0), rrf.getOrDefault(a, 0.0)));
        List<ImageCandidate> merged = new ArrayList<>(keys.size());
        for (int i = 0; i < keys.size(); i++) {
            ImageCandidate c = bestByImg.get(keys.get(i));
            merged.add(new ImageCandidate(c.imageUrl(), c.sourcePageUrl(), c.sourceTitle(), c.apiDescription(),
                    i + 1, c.resultRank(), query, c.origin(), c.sourceEvidence()));
        }
        int topLevel = (int) merged.stream().filter(c -> c.origin() == ImageCandidate.Origin.TOP_LEVEL).count();
        Map<String, ImageSearchResult.ResultPage> pagesByUrl = new java.util.LinkedHashMap<>();
        for (ImageSearchResult.ResultPage rp : memeResult.resultPages()) {
            pagesByUrl.putIfAbsent(tw.edu.nccu.memedetective.ranking.SiteExplorer.normalize(rp.url()), rp);
        }
        for (ImageSearchResult.ResultPage rp : original.resultPages()) {
            pagesByUrl.putIfAbsent(tw.edu.nccu.memedetective.ranking.SiteExplorer.normalize(rp.url()), rp);
        }
        return new ImageSearchResult(query, List.copyOf(merged),
                original.resultCount() + memeResult.resultCount(),
                original.resultsWithImages() + memeResult.resultsWithImages(),
                topLevel,
                original.skippedUnsafeUrls() + memeResult.skippedUnsafeUrls(),
                List.copyOf(pagesByUrl.values()));
    }

    /**
     * 混合檢索：本機梗圖庫是我們自己確認過、寫了說明的梗圖，融合時排在網路候選前面（本機優先），
     * 網路候選接在後面並維持原本（API／雙查詢 RRF）的順序；P 依融合後的順位計算。
     * 預設 Conservative 模式下，本機圖有 P（前段順位）＋ 0.5 × min(T, V) 的證據加分，因此會固定在最前面。
     */
    public static ImageSearchResult fuseLocal(String query, ImageSearchResult web, List<ImageCandidate> local) {
        if (local == null || local.isEmpty()) return web;
        final int k = 10;
        List<ImageCandidate> all = new ArrayList<>(web.candidates());
        all.addAll(local);
        Map<ImageCandidate, Double> rrf = new java.util.IdentityHashMap<>();
        for (ImageCandidate c : web.candidates()) rrf.put(c, 1.0 / (k + c.apiRank()));
        for (int i = 0; i < local.size(); i++) rrf.put(local.get(i), 1.0 / (k + i + 1));
        all.sort((a, b) -> {
            boolean la = a.origin() == ImageCandidate.Origin.LOCAL_LIBRARY, lb = b.origin() == ImageCandidate.Origin.LOCAL_LIBRARY;
            if (la != lb) return la ? -1 : 1;
            return Double.compare(rrf.get(b), rrf.get(a));
        });
        List<ImageCandidate> merged = new ArrayList<>(all.size());
        for (int i = 0; i < all.size(); i++) {
            ImageCandidate c = all.get(i);
            merged.add(new ImageCandidate(c.imageUrl(), c.sourcePageUrl(), c.sourceTitle(), c.apiDescription(),
                    i + 1, c.resultRank(), query, c.origin(), c.sourceEvidence()));
        }
        return new ImageSearchResult(query, List.copyOf(merged), web.resultCount(), web.resultsWithImages(),
                web.topLevelImages(), web.skippedUnsafeUrls(), web.resultPages());
    }

    private static final Pattern HEX_OR_ID_TOKEN = Pattern.compile("(?i)^[0-9a-f]{8,}$|^(?=.*\\d)(?=.*[a-f])[0-9a-f]{4,}$");
    private static final Pattern NON_LATIN_SCRIPT = Pattern.compile("[\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}\\p{IsThai}\\p{IsCyrillic}\\p{IsArabic}\\p{IsGreek}]");
    private static final Pattern TWO_UNICODE_LETTERS = Pattern.compile("\\p{L}{2,}");

    /** O(n) 線性時間判斷是否為隨機 Base64 / CDN 亂碼 ID（無正規式回溯風險）。 */
    private static boolean isRandomCdnId(String tok) {
        int len = tok.length();
        if (len < 12) return false;
        boolean hasLower = false, hasUpper = false, hasDigit = false;
        int caseSwitches = 0;
        int prevCase = 0; // 1=lower, 2=upper
        for (int i = 0; i < len; i++) {
            char c = tok.charAt(i);
            if (c >= 'a' && c <= 'z') {
                hasLower = true;
                if (prevCase == 2) caseSwitches++;
                prevCase = 1;
            } else if (c >= 'A' && c <= 'Z') {
                hasUpper = true;
                if (prevCase == 1) caseSwitches++;
                prevCase = 2;
            } else if (c >= '0' && c <= '9') {
                hasDigit = true;
                prevCase = 0;
            } else if (c == '~' || c == '=') {
                prevCase = 0;
            } else {
                return false;
            }
        }
        return (hasLower && hasUpper && hasDigit) || (len >= 16 && caseSwitches >= 5);
    }

    private static final Pattern CAMEL_CASE_WORD = Pattern.compile("[A-Z][a-z]*|[a-z]+");
    private static final Pattern PURE_ASCII_LETTERS = Pattern.compile("[A-Za-z]+");

    /** 判斷純英文字母 token 是否為可讀的駝峰檔名（如 SuccessKid、WomanYellingAtACat），並拆成單字。 */
    private static List<String> splitReadableCamelCase(String tok) {
        if (tok.length() < 4 || !PURE_ASCII_LETTERS.matcher(tok).matches()) return List.of();
        boolean hasUpper = false, hasLower = false;
        for (int i = 0; i < tok.length(); i++) {
            char c = tok.charAt(i);
            if (c >= 'A' && c <= 'Z') hasUpper = true;
            else hasLower = true;
        }
        if (!hasUpper || !hasLower) return List.of();
        List<String> parts = new ArrayList<>();
        Matcher m = CAMEL_CASE_WORD.matcher(tok);
        int longWords = 0;
        while (m.find()) {
            String part = m.group();
            parts.add(part);
            if (part.length() >= 3) longWords++;
        }
        // 至少拆出 2 段且有 2 個以上 >=3 字母的實詞（如 Success+Kid、Woman+Yelling+At+A+Cat），排除隨機單字母亂碼
        if (parts.size() >= 2 && longWords >= 2 && (double) tok.length() / parts.size() >= 2.5) {
            return parts;
        }
        return List.of();
    }

    /**
     * 檔名轉成可比對文字：URL 解碼、去副檔名、把 - _ + . 換成空白，並拆分可讀駝峰檔名（如 SuccessKid、WomanYellingAtACat）；
     * 支援所有 Unicode 語系（中／日／韓／歐／俄／阿／泰），同時排除純數字、UUID、長十六進位雜湊與隨機 CDN ID。
     */
    static String filenameText(String imageUrl) {
        String seg = lastSegment(imageUrl);
        if (seg.isEmpty()) return "";
        try {
            seg = URLDecoder.decode(seg.replace("+", "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ignored) {
            // 保留原字串
        }
        int dot = seg.lastIndexOf('.');
        if (dot > 0) seg = seg.substring(0, dot);
        // 去掉 TikTok 等 CDN 附加在檔名尾端的轉換參數（例如 ~tplv-tiktokx-origin）
        int tilde = seg.indexOf('~');
        if (tilde > 0) seg = seg.substring(0, tilde);
        String text = seg.replaceAll("[-_+.]+", " ").strip();
        if (text.isEmpty()) return "";
        int meaningfulWords = 0;
        int hexSegments = 0;
        List<String> cleanTokens = new ArrayList<>();
        String[] tokens = text.split("\\s+");
        for (String tok : tokens) {
            if (tok.isEmpty()) continue;
            if (tok.matches("\\d+")) {
                if (tok.length() <= 4) cleanTokens.add(tok);
                continue;
            }
            if (HEX_OR_ID_TOKEN.matcher(tok).matches()) {
                hexSegments++;
                continue;
            }
            List<String> camel = splitReadableCamelCase(tok);
            if (!camel.isEmpty()) {
                meaningfulWords += camel.size();
                cleanTokens.addAll(camel);
                continue;
            }
            if (isRandomCdnId(tok)) continue;
            if (NON_LATIN_SCRIPT.matcher(tok).find()) {
                meaningfulWords++;
                cleanTokens.add(tok);
            } else if (TWO_UNICODE_LETTERS.matcher(tok).find() && !tok.matches(".*\\d{3,}.*")) {
                meaningfulWords++;
                cleanTokens.add(tok);
            }
        }
        // UUID 形式（多個 hex 片段，且幾乎無正常詞）視為雜湊檔名
        if (meaningfulWords == 0) return "";
        if (hexSegments >= 3 && meaningfulWords <= 1 && tokens.length >= 4) return "";
        return String.join(" ", cleanTokens);
    }

    private static String lastSegment(String url) {
        try {
            String p = URI.create(url).getPath();
            if (p == null) return "";
            int slash = p.lastIndexOf('/');
            return slash >= 0 ? p.substring(slash + 1) : p;
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private Map<String, FetchedPage> fetchSourcePages(List<ImageCandidate> candidates) {
        Set<String> urls = new LinkedHashSet<>();
        for (ImageCandidate c : candidates) {
            if (c.hasSource() && urls.size() < MAX_SOURCE_PAGES) urls.add(c.sourcePageUrl());
        }
        Map<String, FetchedPage> out = new HashMap<>();
        if (urls.isEmpty()) return out;
        Map<String, Future<FetchedPage>> futures = new java.util.LinkedHashMap<>();
        for (String u : urls) futures.put(u, crawlExecutor.submit(() -> html.fetch(u)));
        long deadlineNanos = System.nanoTime() + SOURCE_FETCH_BUDGET_MS * 1_000_000L;
        for (var e : futures.entrySet()) {
            long remainingMs = Math.max(0L, (deadlineNanos - System.nanoTime()) / 1_000_000L);
            try {
                out.put(e.getKey(), e.getValue().get(remainingMs, java.util.concurrent.TimeUnit.MILLISECONDS));
            } catch (java.util.concurrent.TimeoutException ex) {
                e.getValue().cancel(true);
                out.put(e.getKey(), FetchedPage.failure(e.getKey(), tw.edu.nccu.memedetective.ranking.FetchStatus.TIMEOUT, 0, "來源頁抓取逾時"));
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                futures.values().forEach(f -> f.cancel(true));
                out.put(e.getKey(), FetchedPage.failure(e.getKey(), tw.edu.nccu.memedetective.ranking.FetchStatus.NETWORK_ERROR, 0, "中斷"));
            } catch (Exception ex) {
                out.put(e.getKey(), FetchedPage.failure(e.getKey(), tw.edu.nccu.memedetective.ranking.FetchStatus.NETWORK_ERROR, 0, "抓取錯誤"));
            }
        }
        return out;
    }
}
