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
                         @RequestParam(defaultValue = "true") String rerank,
                         @RequestParam(defaultValue = "true") String memeFirst,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_LAMBDA) String lambda,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_MU) String mu,
                         Model model) {
        // 參數用字串接收再自己解析：網址被亂改（lambda=abc）時顯示友善訊息，而不是 400 錯誤頁
        String query = QueryText.clean(q);
        boolean doRerank = !"false".equalsIgnoreCase(rerank.strip());
        boolean doMemeFirst = !"false".equalsIgnoreCase(memeFirst.strip());
        double l = parseOr(lambda, Double.NaN), m = parseOr(mu, Double.NaN);
        model.addAttribute("q", query);
        model.addAttribute("rerank", doRerank);
        model.addAttribute("memeFirst", doMemeFirst);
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
            String memeQuery = doMemeFirst ? ImageRanker.memeQueryFor(query) : "";
            boolean runMemeQuery = !memeQuery.isEmpty() && memeQuery.length() <= 300;
            ImageSearchResult result;
            if (!runMemeQuery) {
                result = service.searchImages(query, MAX_RESULTS);
            } else {
                // 原查詢與梗圖補強查詢並行送出，降低雙查詢延遲約一半
                java.util.concurrent.ExecutorService pool = java.util.concurrent.Executors.newFixedThreadPool(2);
                try {
                    java.util.concurrent.Future<ImageSearchResult> origFuture =
                            pool.submit(() -> service.searchImages(query, MAX_RESULTS));
                    java.util.concurrent.Future<ImageSearchResult> memeFuture = pool.submit(() -> {
                        try {
                            return service.searchImages(memeQuery, MAX_RESULTS);
                        } catch (TavilySearchService.SearchException ignored) {
                            return null;
                        }
                    });
                    result = unwrapSearchFuture(origFuture);
                    ImageSearchResult memeResult = null;
                    try {
                        memeResult = memeFuture.get();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } catch (java.util.concurrent.ExecutionException ignored) {
                        // 補強查詢失敗時退回原始查詢結果，不中斷搜尋
                    }
                    if (memeResult != null && !memeResult.candidates().isEmpty()) {
                        result = ImageRanker.fuseRrf(query, result, memeResult);
                        model.addAttribute("memeQuery", memeQuery);
                    }
                } finally {
                    pool.shutdownNow();
                }
            }
            model.addAttribute("result", result);
            if (doRerank) model.addAttribute("ranking", ranker.rank(result, l, m));
        } catch (TavilySearchService.SearchException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "images";
    }

    private static ImageSearchResult unwrapSearchFuture(java.util.concurrent.Future<ImageSearchResult> f) {
        try {
            return f.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TavilySearchService.SearchException("搜尋已中斷，請重試。");
        } catch (java.util.concurrent.ExecutionException e) {
            if (e.getCause() instanceof TavilySearchService.SearchException se) throw se;
            if (e.getCause() instanceof RuntimeException re) throw re;
            throw new TavilySearchService.SearchException("搜尋連線逾時或回應異常，請檢查網路後重試。");
        }
    }

    static double parseOr(String s, double fallback) {
        try {
            return s == null || s.isBlank() ? fallback : Double.parseDouble(s.strip());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
