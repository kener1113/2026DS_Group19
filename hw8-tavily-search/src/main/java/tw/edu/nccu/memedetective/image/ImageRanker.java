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
 * Stage 3 圖片重排：FinalScore = (P + λ·K + μ·V) × noisePenalty。
 *
 * <ul>
 *   <li>P = 1 / log₂(baseRank + 1)：保留 API 原始順位當基準。</li>
 *   <li>K：網頁文字證據（來源頁標題、alt、caption、附近文字、檔名）的加權覆蓋率，見 {@link EvidenceField}。</li>
 *   <li>V：Tavily 依圖片內容產生的描述的覆蓋率（取代尚未實作的 OCR 分數 O）。</li>
 *   <li>查詢以「概念」計分（見 {@link QueryTerm}）：w(c) = baseWeight × IDF，IDF = ln(1 + N / df)，
 *       df 為證據含有該概念任一寫法的候選數。候選中都找不到的概念（df = 0）無法區分候選，不放進分母。</li>
 *   <li>coverage(F) = Σ w(c)·level(c, F) / Σ w(c)；level 為 1（主要寫法）、0.5（只有翻譯或同義寫法）或 0。
 *       欄位不存在或讀不到時記為 Missing，不加分。</li>
 *   <li>疑似 logo、頭像、圖示或小圖的候選乘上 noisePenalty（預設 0.25），保留在結果中並標示原因。</li>
 * </ul>
 * 所有係數都是本組的初始設計，需要用固定測試案例驗證，不代表最佳值。
 */
@Service
public class ImageRanker {
    public static final double DEFAULT_LAMBDA = 1.0;
    public static final double DEFAULT_MU = 1.0;
    public static final double NOISE_PENALTY = 0.25;
    public static final double MEME_SITE_BOOST = 0.25;
    public static final double MEME_TEXT_BOOST = 0.15;
    static final int MAX_SOURCE_PAGES = 10;
    static final int SMALL_IMAGE_PX = 100;
    static final int MIN_K_WEIGHT_DENOM = 3;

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
        List<RankedImage> scored = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ImageCandidate c = candidates.get(i);
            List<Evidence> evidence = new ArrayList<>();
            double kSum = 0;
            int presentKWeight = 0;
            double v = 0;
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
                if (f == EvidenceField.DESCRIPTION) v = cov;
                else {
                    kSum += f.kWeight() * cov;
                    presentKWeight += f.kWeight();
                }
            }
            // 平滑分母：缺少來源頁時不硬除以 9（避免頂層圖被過度懲罰），但至少除以 3 防止單靠檔名就拿滿分
            double k = presentKWeight == 0 ? 0 : kSum / Math.max(presentKWeight, MIN_K_WEIGHT_DENOM);
            double p = 1.0 / (Math.log(c.apiRank() + 1) / Math.log(2));
            // 主題門檻（Topic-Gated Meme Boost）：僅在 memeFirst 啟用且命中主題時給予 M 加分
            MemeSignal meme = (memeFirst && (!hasActiveTopic || hitTopic)) ? memeSignal(c, texts.get(i)) : new MemeSignal(0, "");
            tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty noise = noisePenalty(c, texts.get(i), contexts.get(i), memeFirst);
            double penalty = noise.factor();
            double fin = (p + lambda * k + mu * v + meme.boost()) * penalty;
            scored.add(new RankedImage(c, c.apiRank(), 0, p, k, v, meme.boost(), meme.reason(), penalty, noise.reason(), 1.0, fin, evidence));
        }

        // 4. 依初始分數排序後套用「同來源頁多樣性衰減」（避免單一網頁洗版 Top-5），記錄衰減係數供公式透明呈現
        scored.sort(Comparator.comparingDouble(RankedImage::finalScore).reversed()
                .thenComparingInt(RankedImage::baseRank));
        Map<String, Integer> pageSeen = new HashMap<>();
        List<RankedImage> diversified = new ArrayList<>(scored.size());
        for (RankedImage r : scored) {
            double decay = 1.0;
            if (r.candidate().hasSource()) {
                String srcKey = tw.edu.nccu.memedetective.ranking.SiteExplorer.normalize(r.candidate().sourcePageUrl());
                int nth = pageSeen.merge(srcKey, 1, Integer::sum);
                if (nth == 2) decay = 0.85;
                else if (nth == 3) decay = 0.72;
                else if (nth >= 4) decay = 0.62;
            }
            if (decay < 1.0) {
                diversified.add(new RankedImage(r.candidate(), r.baseRank(), 0, r.p(), r.k(), r.v(),
                        r.memeBoost(), r.memeReason(), r.noisePenalty(), r.noiseReason(), decay, r.finalScore() * decay, r.evidence()));
            } else {
                diversified.add(r);
            }
        }
        diversified.sort(Comparator.comparingDouble(RankedImage::finalScore).reversed()
                .thenComparingInt(RankedImage::baseRank));
        List<RankedImage> ranked = new ArrayList<>();
        for (int i = 0; i < diversified.size(); i++) {
            RankedImage r = diversified.get(i);
            ranked.add(new RankedImage(r.candidate(), r.baseRank(), i + 1, r.p(), r.k(), r.v(),
                    r.memeBoost(), r.memeReason(), r.noisePenalty(), r.noiseReason(), r.diversityDecay(), r.finalScore(), r.evidence()));
        }
        int fetched = pages.size() - failed;
        return new ImageRanking(search.query(), terms, lambda, mu, NOISE_PENALTY, fetched, failed, ranked);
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
        // 3. 英文輕量單複數變體（cats ↔ cat、memes ↔ meme、stories ↔ story）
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
        if (!c.apiDescription().isBlank()) t.put(EvidenceField.DESCRIPTION, c.apiDescription());
        else m.put(EvidenceField.DESCRIPTION, local ? "本機梗圖庫沒有描述檔" : "Tavily 未提供描述");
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
        contexts.add(ctx);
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
        return noisePenalty(c, texts, ctx, true);
    }

    static tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty noisePenalty(
            ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx, boolean memeFirst) {
        var none = tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty.NONE;
        String path;
        String host = "";
        String query = "";
        try {
            URI u = URI.create(c.imageUrl());
            path = u.getPath() == null ? "" : u.getPath();
            host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            query = u.getRawQuery() == null ? "" : u.getRawQuery();
        } catch (IllegalArgumentException e) {
            path = "";
        }
        if (TRACKER_HOST.matcher(host).find() || TRACKER_PATH.matcher(path).find()) {
            return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                    NOISE_PENALTY, "追蹤像素／廣告統計網址（" + host + "），不是圖片");
        }
        if (SIGNED_CDN_HOST.matcher(host).find()) {
            Matcher oe = SIGNED_EXPIRY.matcher(query);
            if (oe.find() && Long.parseLong(oe.group(1), 16) * 1000 < System.currentTimeMillis()) {
                return new tw.edu.nccu.memedetective.ranking.SitePolicy.Penalty(
                        NOISE_PENALTY, "Instagram／Facebook 圖片網址的簽章已過期（oe 參數），圖片無法顯示");
            }
        }
        Matcher url = NOISE_URL.matcher(path);
        while (url.find()) {
            if (url.group(1).equalsIgnoreCase("icon") && NOT_REALLY_ICON.matcher(path).find()) continue;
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
            String newsHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                    tw.edu.nccu.memedetective.ranking.SitePolicy.NEWS_HOSTS, c.sourcePageUrl(), c.imageUrl());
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

    /** 梗圖優先加權信號：來自已知梗圖專門站（+0.25）或文字含梗圖特徵（+0.15）。 */
    record MemeSignal(double boost, String reason) {}

    static MemeSignal memeSignal(ImageCandidate c, Map<EvidenceField, String> texts) {
        double boost = 0;
        List<String> reasons = new ArrayList<>();
        String memeHost = tw.edu.nccu.memedetective.ranking.SitePolicy.matchingHost(
                tw.edu.nccu.memedetective.ranking.SitePolicy.MEME_HOSTS, c.sourcePageUrl(), c.imageUrl());
        if (memeHost != null) {
            boost += MEME_SITE_BOOST;
            reasons.add("梗圖專門站 " + memeHost);
        }
        for (EvidenceField f : List.of(EvidenceField.DESCRIPTION, EvidenceField.TITLE, EvidenceField.ALT, EvidenceField.FILENAME)) {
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
     * 混合檢索：網路候選（已依 API／雙查詢 RRF 排好）與本機梗圖庫候選各自視為一份排名，
     * 用權重相同的 RRF（k = 10）融合成一份順位，P 依融合後的順位計算；同分時網路候選在前。
     */
    public static ImageSearchResult fuseLocal(String query, ImageSearchResult web, List<ImageCandidate> local) {
        if (local == null || local.isEmpty()) return web;
        final int k = 10;
        List<ImageCandidate> all = new ArrayList<>(web.candidates());
        all.addAll(local);
        Map<ImageCandidate, Double> rrf = new java.util.IdentityHashMap<>();
        for (ImageCandidate c : web.candidates()) rrf.put(c, 1.0 / (k + c.apiRank()));
        for (int i = 0; i < local.size(); i++) rrf.put(local.get(i), 1.0 / (k + i + 1));
        all.sort((a, b) -> Double.compare(rrf.get(b), rrf.get(a)));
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

    /**
     * 檔名轉成可比對文字：URL 解碼、去副檔名、把 - _ + . 換成空白；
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
        for (var e : futures.entrySet()) {
            try {
                out.put(e.getKey(), e.getValue().get());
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
