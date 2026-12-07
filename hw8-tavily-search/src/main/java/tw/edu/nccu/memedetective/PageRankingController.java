package tw.edu.nccu.memedetective;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tw.edu.nccu.memedetective.ranking.Keyword;
import tw.edu.nccu.memedetective.ranking.KeywordParser;
import tw.edu.nccu.memedetective.ranking.PageNode;
import tw.edu.nccu.memedetective.ranking.RankingEngine;

/**
 * Stage 0/1/3 頁面：
 * <ul>
 *   <li>手動輸入網址＋關鍵字權重 → 抓取真實網頁、計數、Page Ranking。</li>
 *   <li>只輸入 q → 先用 Tavily 取得真實網址，再用 Java 依關鍵字重排（顯示原始順位與新順位）。</li>
 * </ul>
 */
@Controller
public class PageRankingController {
    private final RankingEngine engine;
    private final TavilySearchService search;

    public PageRankingController(RankingEngine engine, TavilySearchService search) {
        this.engine = engine;
        this.search = search;
    }

    @GetMapping("/pages")
    public String pages(@RequestParam(defaultValue = "") String q,
                        @RequestParam(defaultValue = "") String urls,
                        @RequestParam(defaultValue = "") String keywords,
                        @RequestParam(defaultValue = "true") String memeFirst,
                        Model model) {
        String query = QueryText.clean(q);
        boolean doMemeFirst = !"false".equalsIgnoreCase(memeFirst.strip());
        model.addAttribute("q", query);
        model.addAttribute("urls", urls);
        model.addAttribute("keywords", keywords);
        model.addAttribute("memeFirst", doMemeFirst);
        if (query.isEmpty() && urls.isBlank()) return "pages";
        try {
            List<String> urlList;
            String source;
            boolean applyMemeFirst = false;
            if (!urls.isBlank()) {
                urlList = Arrays.stream(urls.split("\\s+")).filter(s -> !s.isBlank()).toList();
                source = "手動輸入網址";
            } else {
                if (query.length() > 300) throw new IllegalArgumentException("關鍵字請勿超過 300 個字。");
                applyMemeFirst = doMemeFirst;
                List<TavilySearchService.Result> found = List.of();
                String memeQuery = doMemeFirst ? tw.edu.nccu.memedetective.ranking.SitePolicy.memeQueryFor(query) : "";
                if (!memeQuery.isEmpty() && memeQuery.length() <= 300) {
                    try {
                        found = search.search(memeQuery);
                    } catch (TavilySearchService.SearchException ignored) {
                        found = List.of();
                    }
                    if (found != null && !found.isEmpty()) model.addAttribute("memeQuery", memeQuery);
                }
                if (found == null || found.isEmpty()) found = search.search(query);
                urlList = found.stream().map(TavilySearchService.Result::url).toList();
                source = "Tavily 搜尋「" + query + "」";
                if (urlList.isEmpty()) {
                    model.addAttribute("error", "Tavily 沒有回傳任何網址，無法排名。");
                    return "pages";
                }
            }
            List<Keyword> parsed = keywords.isBlank()
                    ? autoKeywordsFromQuery(query, applyMemeFirst)
                    : KeywordParser.parse(keywords);
            List<PageNode> ranked = engine.rankPages(urlList, parsed, applyMemeFirst);
            // 僅在使用者手動填寫 keywords 時回填正規化結果；留空自動拆詞時保持空白，避免下次改搜新 q 時沿用舊關鍵字
            if (!keywords.isBlank()) {
                model.addAttribute("keywords", parsed.stream()
                        .map(k -> k.term() + ":" + formatWeight(k.weight())).collect(Collectors.joining(", ")));
            }
            model.addAttribute("parsedKeywords", parsed);
            model.addAttribute("pages", ranked);
            model.addAttribute("source", source);
            model.addAttribute("okCount", ranked.stream().filter(PageNode::isRanked).count());
            RelatedTerms.fromPages(model, query, parsed, ranked);
            // 搜尋引擎總會回傳「差不多」的網頁（實測：亂打的查詢也有結果），全部 0 分時要明講
            model.addAttribute("allZero", ranked.stream().filter(PageNode::isRanked).allMatch(p -> p.getScore() == 0)
                    && ranked.stream().anyMatch(PageNode::isRanked));
        } catch (IllegalArgumentException | TavilySearchService.SearchException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "pages";
    }

    /** 多語系功能詞在每個網頁都大量出現，只會稀釋排名；從搜尋詞自動產生關鍵字時略過（使用者手動輸入的不受影響）。 */
    static final java.util.Set<String> STOPWORDS = tw.edu.nccu.memedetective.image.QueryExpander.STOPWORDS;

    static final int MAX_AUTO_TERM = 30;

    static List<String> keywordsFromQuery(String query) {
        if (query == null || query.isBlank()) return List.of();
        List<String> all = Arrays.stream(query.split("\\s+"))
                .map(tw.edu.nccu.memedetective.image.QueryExpander::stripEdgePunctuation)
                .filter(s -> !s.isBlank()).toList();
        List<String> kept = all.stream().filter(s -> !STOPWORDS.contains(s.toLowerCase(java.util.Locale.ROOT))).toList();
        // 一長串沒有空白的輸入（實測：300 個「梗」）整串變成一個關鍵字只會讓表格爆寬、分數全 0，截到 30 字
        return (kept.isEmpty() ? all : kept).stream()
                .map(t -> t.codePointCount(0, t.length()) > MAX_AUTO_TERM ? t.substring(0, t.offsetByCodePoints(0, MAX_AUTO_TERM)) : t)
                .distinct().limit(tw.edu.nccu.memedetective.ranking.KeywordParser.MAX_KEYWORDS).toList();
    }

    /**
     * 從搜尋詞直接建立 Keyword 清單（不經過 KeywordParser 的冒號權重語法，避免 Re:Zero 或 10:30 報錯或竄改權重）。
     * 梗圖優先模式下若含主題詞，格式詞（meme／梗圖／ミーム／짤／мем 等）權重降為 GENRE_WEIGHT（0.25）。
     */
    static List<Keyword> autoKeywordsFromQuery(String query, boolean memeFirst) {
        List<String> terms = keywordsFromQuery(query);
        boolean hasTopic = terms.stream().anyMatch(t -> !tw.edu.nccu.memedetective.image.QueryExpander.isGenreTerm(t));
        java.util.Map<String, Keyword> dedup = new java.util.LinkedHashMap<>();
        for (String t : terms) {
            double w = (memeFirst && hasTopic && tw.edu.nccu.memedetective.image.QueryExpander.isGenreTerm(t))
                    ? tw.edu.nccu.memedetective.image.QueryExpander.GENRE_WEIGHT : 1.0;
            dedup.putIfAbsent(tw.edu.nccu.memedetective.ranking.KeywordCounter.normalize(t), new Keyword(t, w));
        }
        return new java.util.ArrayList<>(dedup.values());
    }

    static String formatWeight(double w) {
        return w == Math.rint(w) ? String.valueOf((long) w) : String.valueOf(w);
    }
}
