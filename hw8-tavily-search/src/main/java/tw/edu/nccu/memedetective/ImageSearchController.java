package tw.edu.nccu.memedetective;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tw.edu.nccu.memedetective.image.ImageRanker;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import tw.edu.nccu.memedetective.ranking.BackendExecutors;
import tw.edu.nccu.memedetective.ranking.QueryTerms;

/**
 * 圖片搜尋頁：Tavily 即時取得候選（Candidate Retrieval），再用 Java 重排（Exact-Version Ranking）。
 * 排序模式（rerank）：
 * <ul>
 *   <li>{@code conservative}（預設）：P + 0.5 × min(經圖片網址驗證的 alt/caption 覆蓋率 T, Tavily 描述覆蓋率 V)，
 *       見 {@link ImageRanker#rankConservatively}；離線評估與 Tavily 原始順位持平，且沒有舊版的錯誤懲罰。</li>
 *   <li>{@code legacy}：舊版 (P + λ·K + μ·V + M) × 雜訊懲罰 × 多樣性衰減，保留作對照與調 λ、μ。</li>
 *   <li>{@code api}（或 false）：只顯示 API 原始順位。</li>
 * </ul>
 */
@Controller
public class ImageSearchController {
    static final int MAX_RESULTS = 10;
    private final TavilySearchService service;
    private final ImageRanker ranker;
    private final ExecutorService searchExecutor;
    /** 本機梗圖庫（混合檢索第二來源）；單元測試直接 new Controller 時為 null，只用網路候選。 */
    @Autowired(required = false)
    private LocalMemeLibrary localMemes;

    public ImageSearchController(TavilySearchService service, ImageRanker ranker) {
        this(service, ranker, BackendExecutors.shared());
    }

    @Autowired
    public ImageSearchController(TavilySearchService service, ImageRanker ranker, BackendExecutors executors) {
        this.service = service;
        this.ranker = ranker;
        this.searchExecutor = executors.searchExecutor();
    }

    @GetMapping("/images")
    public String images(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = MODE_CONSERVATIVE) String rerank,
                         @RequestParam(defaultValue = "true") String memeFirst,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_LAMBDA) String lambda,
                         @RequestParam(defaultValue = "" + ImageRanker.DEFAULT_MU) String mu,
                         Model model) {
        // 參數用字串接收再自己解析：網址被亂改（lambda=abc）時顯示友善訊息，而不是 400 錯誤頁
        String query = QueryText.clean(q);
        String mode = rankMode(rerank);
        boolean doRerank = !MODE_API.equals(mode);
        boolean doMemeFirst = !"false".equalsIgnoreCase(memeFirst.strip());
        double l = parseOr(lambda, Double.NaN), m = parseOr(mu, Double.NaN);
        model.addAttribute("q", query);
        model.addAttribute("rerank", doRerank);
        model.addAttribute("mode", mode);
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
            QueryTerms.SymbolQuery sq = QueryTerms.translateSymbols(query);
            String searchQuery = sq.searchQuery();
            if (sq.translated(query)) {
                model.addAttribute("emojiQuery", searchQuery);
                model.addAttribute("symbolHintLabel", sq.hintLabel());
            }
            String memeQuery = doMemeFirst ? ImageRanker.memeQueryFor(query) : "";
            boolean runMemeQuery = !memeQuery.isEmpty() && memeQuery.length() <= 300;
            ImageSearchResult result;
            if (!runMemeQuery) {
                result = service.searchImages(searchQuery, MAX_RESULTS);
            } else {
                // 原查詢與梗圖補強查詢透過共用有界執行緒池並行送出，降低雙查詢延遲約一半
                Future<ImageSearchResult> origFuture =
                        searchExecutor.submit(() -> service.searchImages(searchQuery, MAX_RESULTS));
                Future<ImageSearchResult> memeFuture = searchExecutor.submit(() -> {
                    try {
                        return service.searchImages(memeQuery, MAX_RESULTS);
                    } catch (TavilySearchService.SearchException e) {
                        if (!e.isRetryable()) throw e;
                        return null;
                    }
                });
                try {
                    result = unwrapSearchFuture(origFuture);
                } catch (RuntimeException e) {
                    memeFuture.cancel(true);
                    throw e;
                }
                ImageSearchResult memeResult = null;
                try {
                    // 主查詢完成後最多再等補強查詢 3.5 秒，避免次要查詢拖慢整個搜尋回應
                    memeResult = memeFuture.get(3_500L, java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (java.util.concurrent.TimeoutException e) {
                    memeFuture.cancel(true);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    memeFuture.cancel(true);
                } catch (java.util.concurrent.ExecutionException ignored) {
                    // 主查詢已成功時，補強查詢失敗就退回主查詢結果，不中斷搜尋
                }
                if (memeResult != null && !memeResult.candidates().isEmpty()) {
                    result = ImageRanker.fuseRrf(query, result, memeResult);
                    model.addAttribute("memeQuery", memeQuery);
                }
            }
            if (!query.equals(result.query())) {
                result = new ImageSearchResult(query, result.candidates(), result.resultCount(),
                        result.resultsWithImages(), result.topLevelImages(), result.skippedUnsafeUrls(), result.resultPages());
            }
            java.util.List<tw.edu.nccu.memedetective.image.ImageCandidate> local =
                    localMemes == null ? java.util.List.of() : localMemes.search(query);
            if (!local.isEmpty()) {
                result = ImageRanker.fuseLocal(query, result, local);
                model.addAttribute("localCount", local.size());
            }
            if (localMemes != null) {
                java.util.List<tw.edu.nccu.memedetective.image.ImageCandidate> kept = localMemes.withoutBlocked(result.candidates());
                if (kept != result.candidates()) {
                    result = new ImageSearchResult(result.query(), kept, result.resultCount(), result.resultsWithImages(),
                            result.topLevelImages(), result.skippedUnsafeUrls(), result.resultPages());
                }
            }
            model.addAttribute("result", result);
            tw.edu.nccu.memedetective.image.ImageRanking ranking = null;
            if (MODE_CONSERVATIVE.equals(mode)) ranking = ranker.rankConservatively(result);
            else if (MODE_DOMAIN.equals(mode)) ranking = ranker.rank(result, l, m, doMemeFirst);
            if (ranking != null) model.addAttribute("ranking", ranking);
            RelatedTerms.fromImages(model, query, result, ranking);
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

    static final String MODE_CONSERVATIVE = "conservative";
    /** 組員版 Domain-Aware 重排：(P + λK + μV + M + S) × 雜訊懲罰 × 多樣性衰減。舊網址的 legacy 也導向這裡。 */
    static final String MODE_DOMAIN = "domain";
    static final String MODE_API = "api";

    /** 解析排序模式；"false"/"api" 不重排，"domain"（舊網址 "legacy"）為 Domain-Aware 重排，其餘（含舊網址的 "true"）皆用預設修正版。 */
    static String rankMode(String rerank) {
        String r = rerank == null ? "" : rerank.strip().toLowerCase(java.util.Locale.ROOT);
        if (r.equals("false") || r.equals(MODE_API)) return MODE_API;
        if (r.equals(MODE_DOMAIN) || r.equals("legacy")) return MODE_DOMAIN;
        return MODE_CONSERVATIVE;
    }

    static double parseOr(String s, double fallback) {
        try {
            return s == null || s.isBlank() ? fallback : Double.parseDouble(s.strip());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
