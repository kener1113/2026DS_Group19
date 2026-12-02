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
    private final TavilySearchService service;
    private final ImageRanker ranker;

    public ImageSearchController(TavilySearchService service, ImageRanker ranker) {
        this.service = service;
        this.ranker = ranker;
    }

    @GetMapping("/images")
    public String images(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "true") boolean rerank,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_LAMBDA) double lambda,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_MU) double mu,
                         Model model) {
        String query = q.strip();
        model.addAttribute("q", query);
        model.addAttribute("rerank", rerank);
        model.addAttribute("lambda", lambda);
        model.addAttribute("mu", mu);
        if (query.isEmpty()) return "images";
        if (query.length() > 300) {
            model.addAttribute("error", "關鍵字請勿超過 300 個字。");
            return "images";
        }
        if (!Double.isFinite(lambda) || !Double.isFinite(mu) || lambda < 0 || mu < 0 || lambda > 10 || mu > 10) {
            model.addAttribute("error", "λ、μ 必須介於 0 到 10。");
            return "images";
        }
        try {
            ImageSearchResult result = service.searchImages(query, MAX_RESULTS);
            model.addAttribute("result", result);
            if (rerank) model.addAttribute("ranking", ranker.rank(result, lambda, mu));
        } catch (TavilySearchService.SearchException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "images";
    }
}
