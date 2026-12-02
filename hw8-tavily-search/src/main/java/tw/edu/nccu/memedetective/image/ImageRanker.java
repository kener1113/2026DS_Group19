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
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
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
    static final int MAX_SOURCE_PAGES = 10;
    static final int SMALL_IMAGE_PX = 100;

    private static final Pattern NOISE_URL = Pattern.compile(
            "(?i)(logo|avatar|favicon|sprite|badge|emoji|icon|button|spinner|placeholder|noface|nsfw|spacer|blank|transparent|profile[_-]?(pic|image|photo))");
    /** Know Your Meme 把每個條目的主圖放在 /entries/icons/ 底下，這裡的 icon 不是介面圖示。 */
    private static final Pattern NOT_REALLY_ICON = Pattern.compile("(?i)/entries/icons/");
    private static final Pattern NOISE_TEXT = Pattern.compile("(?i)\\b(logo|avatar|icon|profile picture)\\b|頭像|標誌|圖示|商標");
    private static final Pattern RESIZE_FILL = Pattern.compile("resize:fill:(\\d+):(\\d+)");

    private final HtmlHandler html;

    public ImageRanker(HtmlHandler html) {
        this.html = html;
    }

    public ImageRanking rank(ImageSearchResult search, double lambda, double mu) {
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

        // 3. 計分
        List<RankedImage> scored = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            ImageCandidate c = candidates.get(i);
            List<Evidence> evidence = new ArrayList<>();
            double kSum = 0;
            double v = 0;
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
                    hit += q.weight() * level;
                    matched.add(level == 1 ? q.term() : q.term() + "（譯）");
                }
                double cov = weightSum == 0 ? 0 : hit / weightSum;
                evidence.add(new Evidence(f, true, text, cov, matched, ""));
                if (f == EvidenceField.DESCRIPTION) v = cov;
                else kSum += f.kWeight() * cov;
            }
            double k = kSum / EvidenceField.kWeightSum();
            double p = 1.0 / (Math.log(c.apiRank() + 1) / Math.log(2));
            String noise = noiseReason(c, texts.get(i), contexts.get(i));
            double penalty = noise.isEmpty() ? 1.0 : NOISE_PENALTY;
            double fin = (p + lambda * k + mu * v) * penalty;
            scored.add(new RankedImage(c, c.apiRank(), 0, p, k, v, penalty, noise, fin, evidence));
        }

        // 4. 排序：分數高到低，同分保留原始順位
        scored.sort(Comparator.comparingDouble(RankedImage::finalScore).reversed()
                .thenComparingInt(RankedImage::baseRank));
        List<RankedImage> ranked = new ArrayList<>();
        for (int i = 0; i < scored.size(); i++) {
            RankedImage r = scored.get(i);
            ranked.add(new RankedImage(r.candidate(), r.baseRank(), i + 1, r.p(), r.k(), r.v(), r.noisePenalty(),
                    r.noiseReason(), r.finalScore(), r.evidence()));
        }
        int fetched = pages.size() - failed;
        return new ImageRanking(search.query(), terms, lambda, mu, NOISE_PENALTY, fetched, failed, ranked);
    }

    /** 概念命中程度：主要寫法出現 → 1；只有翻譯／同義寫法出現 → 0.5；都沒有 → 0。 */
    static double matchLevel(String normalizedText, QueryTerm q) {
        if (KeywordCounter.countNormalized(normalizedText, q.term()) > 0) return 1;
        for (String v : q.variants()) {
            if (KeywordCounter.countNormalized(normalizedText, v) > 0) return QueryExpander.EXPANSION_WEIGHT;
        }
        return 0;
    }

    private void collect(ImageCandidate c, Map<String, FetchedPage> pages, Map<EvidenceField, String> t,
                         Map<EvidenceField, String> m, List<ImageContext> contexts) {
        if (!c.apiDescription().isBlank()) t.put(EvidenceField.DESCRIPTION, c.apiDescription());
        else m.put(EvidenceField.DESCRIPTION, "Tavily 未提供描述");
        String file = filenameText(c.imageUrl());
        if (!file.isEmpty()) t.put(EvidenceField.FILENAME, file);
        else m.put(EvidenceField.FILENAME, "網址沒有可讀的檔名");

        ImageContext ctx = null;
        if (!c.hasSource()) {
            for (EvidenceField f : List.of(EvidenceField.TITLE, EvidenceField.ALT, EvidenceField.CAPTION, EvidenceField.NEARBY)) {
                m.put(f, "沒有來源頁");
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

    /** 先比對完整網址；找不到時比對檔名（同一張圖常經過不同 CDN 或尺寸參數）。 */
    static ImageContext findImage(List<ImageContext> images, String imageUrl) {
        String key = ImageCandidate.normalize(imageUrl);
        for (ImageContext ic : images) if (ImageCandidate.normalize(ic.src()).equals(key)) return ic;
        String name = lastSegment(imageUrl);
        if (name.length() < 8) return null;
        for (ImageContext ic : images) if (lastSegment(ic.src()).equals(name)) return ic;
        return null;
    }

    static String noiseReason(ImageCandidate c, Map<EvidenceField, String> texts, ImageContext ctx) {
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
            return "網址含「" + url.group(1) + "」，疑似 logo／頭像／圖示／佔位圖";
        }
        if (path.toLowerCase(Locale.ROOT).endsWith(".svg")) return "SVG 向量圖，多為介面圖示";
        Matcher fill = RESIZE_FILL.matcher(c.imageUrl());
        if (fill.find() && Math.max(Integer.parseInt(fill.group(1)), Integer.parseInt(fill.group(2))) <= SMALL_IMAGE_PX) {
            return "網址指定縮成 " + fill.group(1) + "×" + fill.group(2) + " 的小圖";
        }
        for (EvidenceField f : List.of(EvidenceField.DESCRIPTION, EvidenceField.ALT)) {
            String text = texts.get(f);
            if (text == null) continue;
            Matcher tm = NOISE_TEXT.matcher(text);
            if (tm.find()) return EvidenceField.valueOf(f.name()).label() + "提到「" + tm.group() + "」，疑似 logo／頭像";
        }
        if (ctx != null && ctx.width() > 0 && ctx.height() > 0 && Math.max(ctx.width(), ctx.height()) <= SMALL_IMAGE_PX) {
            return "網頁標示尺寸 " + ctx.width() + "×" + ctx.height() + "，是小圖";
        }
        return "";
    }

    /** 檔名轉成可比對文字：URL 解碼、去副檔名、把 - _ + . 換成空白；純亂碼（沒有連續 3 個字母或任何中文）視為沒有檔名。 */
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
        String text = seg.replaceAll("[-_+.]+", " ").strip();
        boolean readable = Pattern.compile("[A-Za-z]{3,}|\\p{IsHan}").matcher(text).find();
        return readable ? text : "";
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
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(4, urls.size()));
        try {
            Map<String, Future<FetchedPage>> futures = new HashMap<>();
            for (String u : urls) futures.put(u, pool.submit(() -> html.fetch(u)));
            for (var e : futures.entrySet()) {
                try {
                    out.put(e.getKey(), e.getValue().get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    out.put(e.getKey(), FetchedPage.failure(e.getKey(), tw.edu.nccu.memedetective.ranking.FetchStatus.NETWORK_ERROR, 0, "中斷"));
                } catch (Exception ex) {
                    out.put(e.getKey(), FetchedPage.failure(e.getKey(), tw.edu.nccu.memedetective.ranking.FetchStatus.NETWORK_ERROR, 0, "抓取錯誤"));
                }
            }
            return out;
        } finally {
            pool.shutdownNow();
        }
    }
}
