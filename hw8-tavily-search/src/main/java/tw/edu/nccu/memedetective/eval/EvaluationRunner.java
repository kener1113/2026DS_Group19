package tw.edu.nccu.memedetective.eval;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;
import tw.edu.nccu.memedetective.TavilySearchService;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.image.ImageRanker;
import tw.edu.nccu.memedetective.image.ImageRanking;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import tw.edu.nccu.memedetective.image.RankedImage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

/**
 * 離線評估流程：
 * <ol>
 *   <li>capture：對每個案例呼叫一次 Tavily，存下原始回應與來源頁 HTML。之後所有比較都用同一份候選池。</li>
 *   <li>sheets：產生每個案例的候選圖一覽（labeling.html），方便人工標記 EXACT / TEMPLATE。</li>
 *   <li>evaluate：用存檔重播，比較 API 原始順位與不同重排設定，輸出 results.md 與 results.csv。</li>
 * </ol>
 */
public class EvaluationRunner {
    public static final int MAX_RESULTS = 10;

    /** 要比較的排序方法：名稱、是否重排、λ、μ、是否啟用雙查詢 RRF 融合。 */
    public record Variant(String name, boolean rerank, double lambda, double mu, boolean dualQueryRrf) {
        public Variant(String name, boolean rerank, double lambda, double mu) {
            this(name, rerank, lambda, mu, false);
        }
    }

    public static final List<Variant> VARIANTS = List.of(
            new Variant("API 原始順位", false, 0, 0),
            new Variant("重排 λ=0.4 μ=0.6（預設）", true, ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU),
            new Variant("雙查詢 RRF + 重排 λ=0.4 μ=0.6", true, ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU, true),
            new Variant("重排 λ=1 μ=1（高權重對照）", true, 1, 1),
            new Variant("只用網頁文字 K（μ=0）", true, 1, 0),
            new Variant("只用 Tavily 描述 V（λ=0）", true, 0, 1));

    private static final Variant DUAL = new Variant("雙查詢 RRF + K+V", true, 1, 1, true);

    private final EvalStore store;

    public EvaluationRunner(EvalStore store) {
        this.store = store;
    }

    public List<String> capture(TavilySearchService tavily, HtmlHandler html, boolean overwrite) throws IOException {
        List<String> log = new ArrayList<>();
        for (EvalCase c : store.cases()) {
            if (store.hasTavily(c.id()) && !overwrite) {
                log.add(c.id() + "：已有存檔，略過");
                continue;
            }
            JsonNode json = tavily.imageSearchJson(c.query(), MAX_RESULTS);
            store.resetMemeTavily(c.id());
            ImageSearchResult r = TavilySearchService.parseImages(c.query(), json);
            ImageSearchResult poolForPages = r;
            String memeQuery = ImageRanker.memeQueryFor(c.query());
            if (!memeQuery.isEmpty() && memeQuery.length() <= 300) {
                try {
                    JsonNode memeJson = tavily.imageSearchJson(memeQuery, MAX_RESULTS);
                    store.saveMemeTavily(c.id(), memeJson);
                    ImageSearchResult memeRes = TavilySearchService.parseImages(memeQuery, memeJson);
                    if (!memeRes.candidates().isEmpty()) {
                        poolForPages = ImageRanker.fuseRrf(c.query(), r, memeRes);
                    }
                } catch (TavilySearchService.SearchException e) {
                    if (!e.isRetryable()) throw e;
                }
            }
            Set<String> sources = new LinkedHashSet<>();
            for (ImageCandidate ic : r.candidates()) if (ic.hasSource()) sources.add(ic.sourcePageUrl());
            for (ImageCandidate ic : poolForPages.candidates()) if (ic.hasSource()) sources.add(ic.sourcePageUrl());
            Map<String, HtmlHandler.PageWithHtml> pages = new LinkedHashMap<>();
            for (String u : sources) {
                if (pages.size() >= 20) break;
                pages.put(u, html.fetchWithHtml(u));
            }
            store.savePages(c.id(), pages);
            store.write("replay/" + c.id() + "/captured-at.txt", java.time.Instant.now() + "\n");
            store.saveTavily(c.id(), json);
            long ok = pages.values().stream().filter(p -> p.page().ok()).count();
            log.add(String.format("%s：%d 張候選，來源頁 %d/%d 成功", c.id(), poolForPages.candidates().size(), ok, pages.size()));
        }
        return log;
    }

    ImageSearchResult replay(EvalCase c) throws IOException {
        return TavilySearchService.parseImages(c.query(), store.loadTavily(c.id()));
    }

    ImageSearchResult replayDualRrf(EvalCase c, ImageSearchResult original) throws IOException {
        if (!store.hasMemeTavily(c.id())) return original;
        String memeQuery = ImageRanker.memeQueryFor(c.query());
        ImageSearchResult meme = TavilySearchService.parseImages(memeQuery.isEmpty() ? c.query() : memeQuery, store.loadMemeTavily(c.id()));
        return ImageRanker.fuseRrf(c.query(), original, meme);
    }

    /** 依某個方法排序後的候選（imageUrl 順序）。 */
    List<ImageCandidate> order(EvalCase c, ImageSearchResult r, Variant v) throws IOException {
        if (!v.rerank()) return r.candidates();
        ImageSearchResult input = v.dualQueryRrf() ? replayDualRrf(c, r) : r;
        ImageRanking ranking = new ImageRanker(new ReplayHtmlHandler(store.loadPages(c.id()))).rank(input, v.lambda(), v.mu());
        return ranking.images().stream().map(RankedImage::candidate).toList();
    }

    public List<String> sheets() throws IOException {
        List<String> log = new ArrayList<>();
        Map<String, Map<String, Label>> labels = store.labels();
        for (EvalCase c : store.cases()) {
            if (!store.hasTavily(c.id())) {
                log.add(c.id() + "：沒有存檔，請先 capture");
                continue;
            }
            ImageSearchResult original = replay(c);
            ImageSearchResult r = replayDualRrf(c, original);
            Map<String, ImageCandidate> review = new LinkedHashMap<>();
            for (ImageCandidate ic : original.candidates()) review.putIfAbsent(EvalStore.imageKey(ic.imageUrl()), ic);
            for (ImageCandidate ic : r.candidates()) review.putIfAbsent(EvalStore.imageKey(ic.imageUrl()), ic);
            Map<String, Label> lab = labels.getOrDefault(c.id(), Map.of());
            StringBuilder sb = new StringBuilder();
            sb.append("<!doctype html><meta charset=utf-8><title>").append(esc(c.id())).append(" 標記</title>")
              .append("<style>body{font-family:sans-serif;margin:24px}figure{display:inline-block;width:230px;vertical-align:top;margin:6px;font-size:12px;border:1px solid #ccc;padding:6px}")
              .append("img{width:100%;height:180px;object-fit:contain;background:#eee}.EXACT{border:3px solid #2a7}.TEMPLATE{border:3px solid #db3}code{word-break:break-all}</style>")
              .append("<h1>").append(esc(c.id())).append("：").append(esc(c.query())).append("</h1><p><b>EXACT 定義：</b>").append(esc(c.target()))
              .append("</p><p>先列單查詢候選，再列雙查詢新增候選。依可看見的圖片標記 EXACT／TEMPLATE／NO，無法確認填 UNKNOWN。</p>");
            for (ImageCandidate ic : review.values()) {
                Label l = lab.getOrDefault(EvalStore.imageKey(ic.imageUrl()), Label.UNKNOWN);
                sb.append("<figure class=").append(l).append("><img loading=lazy referrerpolicy=no-referrer src=\"").append(esc(ic.imageUrl())).append("\">")
                  .append("<figcaption>#").append(ic.apiRank()).append(" ").append(l == Label.NO ? "" : "<b>" + l + "</b> ")
                  .append(ic.origin() == ImageCandidate.Origin.TOP_LEVEL ? "頂層" : ic.origin() == ImageCandidate.Origin.LOCAL_LIBRARY ? "本機" : "網頁").append("<br><code>").append(esc(ic.imageUrl())).append("</code><br>")
                  .append(esc(ic.apiDescription())).append("</figcaption></figure>");
            }
            store.write("replay/" + c.id() + "/labeling.html", sb.toString());
            log.add(c.id() + "：" + review.size() + " 張，標記檔條目 " + lab.size() + " 張");
        }
        return log;
    }

    public void exportReviewOrder() throws IOException {
        exportReviewOrder(false);
    }

    public void exportReviewOrder(boolean includeConservative) throws IOException {
        StringBuilder csv = new StringBuilder("case,pool,variant,rank,image_url,label\n");
        Map<String, Map<String, Label>> labels = store.labels();
        for (EvalCase c : store.cases()) {
            if (!store.hasTavily(c.id())) continue;
            ImageSearchResult original = replay(c);
            Map<String, Label> lab = labels.getOrDefault(c.id(), Map.of());
            for (Variant variant : VARIANTS) {
                appendOrder(csv, c.id(), "single", variant.name(), order(c, original, variant), lab);
            }
            if (includeConservative) {
                var ranker = new ImageRanker(new ReplayHtmlHandler(store.loadPages(c.id())));
                var revised = ranker.rankConservatively(original).images().stream()
                        .map(RankedImage::candidate).toList();
                appendOrder(csv, c.id(), "single", "修正版", revised, lab);
            }
            if (store.hasMemeTavily(c.id())) {
                appendOrder(csv, c.id(), "dual", "RRF", replayDualRrf(c, original).candidates(), lab);
                appendOrder(csv, c.id(), "dual", DUAL.name(), order(c, original, DUAL), lab);
            }
        }
        store.write(includeConservative ? "comparison-order.csv" : "review-order.csv", csv.toString());
    }

    /** Offline factorial comparison of the two production ranking modes and two candidate pools. */
    public void exportQualityOrder() throws IOException {
        StringBuilder csv = new StringBuilder("case,pool,variant,rank,image_url,label\n");
        StringBuilder manifest = new StringBuilder("case,query,secondary_query,rrf_status,single_entries,dual_entries\n");
        Map<String, Map<String, Label>> labels = store.labels();
        for (EvalCase c : store.cases()) {
            String secondary = ImageRanker.memeQueryFor(c.query());
            boolean eligible = !secondary.isEmpty() && secondary.length() <= 300;
            manifest.append(csvEsc(c.id())).append(',').append(csvEsc(c.query())).append(',')
                    .append(csvEsc(secondary)).append(',');
            if (!store.hasTavily(c.id())) {
                manifest.append("MISSING_PRIMARY,,\n");
                continue;
            }
            ImageSearchResult primary = replay(c);
            var ranker = new ImageRanker(new ReplayHtmlHandler(store.loadPages(c.id())));
            Map<String, Label> lab = labels.getOrDefault(c.id(), Map.of());
            appendQualityPool(csv, c.id(), "single", "Tavily", primary, ranker, lab);
            if (eligible && !store.hasMemeTavily(c.id())) {
                manifest.append("MISSING_SECONDARY,").append(primary.candidates().size()).append(",\n");
                continue;
            }
            ImageSearchResult dual = eligible ? replayDualRrf(c, primary) : primary;
            String status = eligible ? "CAPTURED" : "NOT_TRIGGERED";
            appendQualityPool(csv, c.id(), "dual", "RRF", dual, ranker, lab);
            manifest.append(status).append(',').append(primary.candidates().size()).append(',')
                    .append(dual.candidates().size()).append('\n');
        }
        store.write("quality-order.csv", csv.toString());
        store.write("quality-pools.csv", manifest.toString());
    }

    private static void appendQualityPool(StringBuilder csv, String id, String pool, String baseline,
                                          ImageSearchResult input, ImageRanker ranker, Map<String, Label> labels) {
        appendOrder(csv, id, pool, baseline, input.candidates(), labels);
        appendOrder(csv, id, pool, "Conservative",
                ranker.rankConservatively(input).images().stream().map(RankedImage::candidate).toList(), labels);
        appendOrder(csv, id, pool, "Domain-Aware",
                ranker.rank(input, ImageRanker.DEFAULT_LAMBDA, ImageRanker.DEFAULT_MU, true)
                        .images().stream().map(RankedImage::candidate).toList(), labels);
    }

    private static void appendOrder(StringBuilder csv, String id, String pool, String variant,
                                    List<ImageCandidate> candidates, Map<String, Label> labels) {
        int rank = 0;
        for (ImageCandidate candidate : candidates) {
            String url = candidate.imageUrl();
            Label label = labels.getOrDefault(EvalStore.imageKey(url), Label.UNKNOWN);
            csv.append(csvEsc(id)).append(',').append(pool).append(',').append(csvEsc(variant))
               .append(',').append(++rank).append(',').append(csvEsc(url)).append(',').append(label).append('\n');
        }
    }

    public String evaluate() throws IOException {
        List<EvalCase> cases = store.cases();
        Map<String, Map<String, Label>> labels = store.labels();
        List<EvalCase> usable = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (EvalCase c : cases) {
            if (!store.hasTavily(c.id())) skipped.add(c.id() + "（沒有存檔）");
            else if (!labels.containsKey(c.id())) skipped.add(c.id() + "（尚未標記）");
            else if (!fullyJudged(replay(c), labels.get(c.id()))) skipped.add(c.id() + "（固定池仍有未確認候選）");
            else usable.add(c);
        }
        // 每個方法、每個案例：[第一個 EXACT 名次, 第一個 EXACT 或 TEMPLATE 名次]
        Map<Variant, List<int[]>> ranks = new LinkedHashMap<>();
        for (Variant v : VARIANTS) ranks.put(v, new ArrayList<>());
        Map<String, Integer> poolSize = new LinkedHashMap<>();
        for (EvalCase c : usable) {
            ImageSearchResult r = replay(c);
            poolSize.put(c.id(), r.candidates().size());
            Map<String, Label> lab = labels.get(c.id());
            for (Variant v : VARIANTS) {
                List<Label> ordered = order(c, r, v).stream()
                        .map(ic -> lab.get(EvalStore.imageKey(ic.imageUrl()))).toList();
                ranks.get(v).add(new int[] {Metrics.firstRank(ordered, false), Metrics.firstRank(ordered, true)});
            }
        }
        List<Integer> baseline = ranks.get(VARIANTS.get(0)).stream().map(a -> a[0]).toList();
        StringBuilder md = new StringBuilder();
        StringBuilder csv = new StringBuilder("case,query,pool,variant,exact_rank,template_rank\n");
        md.append("# MemeDetective 圖片排序評估\n\n");
        md.append("固定池資料來自 eval/replay，").append(usable.size()).append(" 個已標記案例。")
          .append("名次 0 代表已完整人工標記的候選中沒有。V 為 Tavily 圖片描述，並未使用 OCR。\n\n");
        md.append("各重排設定共用原始順位先驗、其他領域加權及多樣性衰減。K 與 V 指各自的係數開關。\n\n");
        if (!skipped.isEmpty()) md.append("未納入：").append(String.join("、", skipped)).append("\n\n");
        md.append("| 方法 | 目標在候選池 | Recall@5 | Recall@10 | Exact Hit@1 | MRR@10 | Template Hit@5 | 比原始順位 好／同／差 |\n");
        md.append("| --- | --- | --- | --- | --- | --- | --- | --- |\n");
        for (Variant v : VARIANTS) {
            Metrics.Summary s = Metrics.summarize(v.name(), ranks.get(v), baseline);
            if (s.cases() == 0) {
                md.append("| ").append(v.name()).append(" | 0/0 | — | — | — | — | — | — |\n");
                continue;
            }
            md.append(String.format(Locale.ROOT, "| %s | %d/%d | %.2f | %.2f | %.2f | %.3f | %.2f | %s |\n", v.name(), s.inPool(), s.cases(),
                    s.recall5(), s.recall10(), s.hit1(), s.mrr10(), s.templateHit5(),
                    v.rerank() ? s.better() + "／" + s.same() + "／" + s.worse() : "—"));
        }
        md.append("\n## 各案例第一個 EXACT 的名次\n\n| 案例 | 查詢 | 候選數 |");
        for (Variant v : VARIANTS) md.append(" ").append(v.name()).append(" |");
        md.append("\n| --- | --- | --- |");
        for (int i = 0; i < VARIANTS.size(); i++) md.append(" --- |");
        md.append("\n");
        for (int i = 0; i < usable.size(); i++) {
            EvalCase c = usable.get(i);
            md.append("| ").append(c.id()).append(" | ").append(c.query()).append(" | ").append(poolSize.get(c.id())).append(" |");
            for (Variant v : VARIANTS) {
                int[] rk = ranks.get(v).get(i);
                md.append(" ").append(rk[0] == 0 ? "—" : rk[0]).append(" |");
                csv.append(c.id()).append(',').append(csvEsc(c.query())).append(',').append(poolSize.get(c.id())).append(',')
                   .append(csvEsc(v.name())).append(',').append(rk[0]).append(',').append(rk[1]).append('\n');
            }
            md.append("\n");
        }
        appendRetrievalComparison(cases, labels, md, csv);
        store.write("results.md", md.toString());
        store.write("results.csv", csv.toString());
        return md.toString();
    }

    private static boolean fullyJudged(ImageSearchResult search, Map<String, Label> labels) {
        return search.candidates().stream().allMatch(candidate -> {
            Label label = labels.get(EvalStore.imageKey(candidate.imageUrl()));
            return label != null && label != Label.UNKNOWN;
        });
    }

    private void appendRetrievalComparison(List<EvalCase> cases, Map<String, Map<String, Label>> labels,
                                           StringBuilder md, StringBuilder csv) throws IOException {
        md.append("\n## 候選池比較（僅納入實際取得第二查詢且兩池皆完整標記的配對）\n\n")
          .append("| 案例 | 單查詢張數 | RRF 張數 | 單查詢 EXACT 在池 | RRF EXACT 在池 | RRF 原始名次 | RRF + K+V 名次 | 狀態 |\n")
          .append("| --- | --- | --- | --- | --- | --- | --- | --- |\n");
        int paired = 0;
        int singleHits = 0;
        int dualHits = 0;
        for (EvalCase c : cases) {
            if (!store.hasTavily(c.id()) || !store.hasMemeTavily(c.id())) {
                md.append("| ").append(c.id()).append(" | — | — | — | — | — | — | 缺少雙查詢存檔 |\n");
                continue;
            }
            ImageSearchResult original = replay(c);
            ImageSearchResult dual = replayDualRrf(c, original);
            md.append("| ").append(c.id()).append(" | ").append(original.candidates().size())
              .append(" | ").append(dual.candidates().size());
            Map<String, Label> lab = labels.getOrDefault(c.id(), Map.of());
            if (!fullyJudged(original, lab) || !fullyJudged(dual, lab)) {
                md.append(" | — | — | — | — | 尚有未確認候選 |\n");
                continue;
            }
            int single = firstExact(original.candidates(), lab);
            int fused = firstExact(dual.candidates(), lab);
            List<ImageCandidate> ranked = order(c, original, DUAL);
            int reranked = firstExact(ranked, lab);
            paired++;
            if (single > 0) singleHits++;
            if (fused > 0) dualHits++;
            md.append(" | ").append(single > 0).append(" | ").append(fused > 0)
              .append(" | ").append(fused).append(" | ").append(reranked).append(" | 已配對 |\n");
            csv.append(c.id()).append(',').append(csvEsc(c.query())).append(',').append(dual.candidates().size())
               .append(',').append(csvEsc(DUAL.name())).append(',').append(reranked).append(',')
               .append(Metrics.firstRank(ranked.stream().map(ic -> lab.get(EvalStore.imageKey(ic.imageUrl()))).toList(), true))
               .append('\n');
        }
        md.append("\n配對樣本數 ").append(paired);
        if (paired > 0) md.append("，EXACT 在候選池：單查詢 ").append(singleHits).append('/').append(paired)
                          .append("，雙查詢 ").append(dualHits).append('/').append(paired);
        md.append("。\n");
    }

    private static int firstExact(List<ImageCandidate> candidates, Map<String, Label> labels) {
        return Metrics.firstRank(candidates.stream().map(ic -> labels.get(EvalStore.imageKey(ic.imageUrl()))).toList(), false);
    }

    private static String esc(String s) {
        return HtmlUtils.htmlEscape(s == null ? "" : s);
    }

    private static String csvEsc(String s) {
        return "\"" + s.replace("\"", "\"\"") + "\"";
    }
}
