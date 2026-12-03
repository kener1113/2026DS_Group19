package tw.edu.nccu.memedetective;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tw.edu.nccu.memedetective.image.ImageRanker;
import tw.edu.nccu.memedetective.image.ImageSearchResult;

/**
 * 圖片搜尋頁：Tavily 即時取得候選（Candidate Retrieval），再用 Java 重排（Exact-Version Ranking）。
 * λ、μ 可由網址調整，方便 Demo 與實驗比較；rerank=false 時只顯示 API 原始順位。
 */
@Controller
public class ImageSearchController {
    static final int MAX_RESULTS = 10;
    private final MultiQueryImageSearch search;
    private final ImageRanker ranker;

    public ImageSearchController(MultiQueryImageSearch search, ImageRanker ranker) {
        this.search = search;
        this.ranker = ranker;
    }

    @GetMapping("/images")
    public String images(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "true") String rerank,
                         @RequestParam(defaultValue = "true") String multi,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_LAMBDA) String lambda,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_MU) String mu,
                         Model model) {
        // 參數用字串接收再自己解析：網址被亂改（lambda=abc）時顯示友善訊息，而不是 400 錯誤頁
        String query = QueryText.clean(q);
        boolean doRerank = !"false".equalsIgnoreCase(rerank.strip());
        boolean doMulti = !"false".equalsIgnoreCase(multi.strip());
        model.addAttribute("multi", doMulti);
        double l = parseOr(lambda, Double.NaN), m = parseOr(mu, Double.NaN);
        model.addAttribute("q", query);
        model.addAttribute("rerank", doRerank);
        model.addAttribute("lambda", Double.isFinite(l) ? l : ImageRanker.DEFAULT_LAMBDA);
        model.addAttribute("mu", Double.isFinite(m) ? m : ImageRanker.DEFAULT_MU);
        if (query.isEmpty()) return "images";
        if (query.length() > 300) {
            model.addAttribute("error", "關鍵字請勿超過 300 個字。");
            return "images";
        }
        if (!Double.isFinite(l) || !Double.isFinite(m) || l < 0 || m < 0 || l > 10 || m > 10) {
            model.addAttribute("error", "λ、μ 必須介於 0 到 10。");
            return "images";
        }
        try {
            MultiQueryImageSearch.Outcome out = search.search(query, MAX_RESULTS, doMulti);
            ImageSearchResult result = out.fused().result();
            model.addAttribute("result", result);
            model.addAttribute("queries", out.queries());
            model.addAttribute("warnings", out.warnings());
            model.addAttribute("foundIn", out.fused().foundIn());
            if (doRerank) model.addAttribute("ranking", ranker.rank(result, l, m));
        } catch (TavilySearchService.SearchException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "images";
    }

    static double parseOr(String s, double fallback) {
        try {
            return s == null || s.isBlank() ? fallback : Double.parseDouble(s.strip());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
