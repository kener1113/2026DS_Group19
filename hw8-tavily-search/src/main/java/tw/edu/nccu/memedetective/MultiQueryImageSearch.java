package tw.edu.nccu.memedetective;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Service;
import tw.edu.nccu.memedetective.image.ImageFusion;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import tw.edu.nccu.memedetective.image.QueryPlanner;

/**
 * 圖片搜尋：一個查詢展開成最多 3 個（{@link QueryPlanner}），平行呼叫 Tavily，再用 RRF 合併（{@link ImageFusion}）。
 * 每個查詢各花 1 次 Tavily 額度；原查詢失敗就整個失敗，補充查詢失敗只記警告、不影響結果。
 */
@Service
public class MultiQueryImageSearch {
    /** @param queries 實際搜尋的查詢；@param warnings 補充查詢失敗的說明 */
    public record Outcome(ImageFusion.Fused fused, List<String> queries, List<String> warnings) {}

    private final TavilySearchService tavily;

    public MultiQueryImageSearch(TavilySearchService tavily) {
        this.tavily = tavily;
    }

    public Outcome search(String query, int maxResults, boolean multi) {
        List<String> queries = multi ? QueryPlanner.plan(query) : List.of(query);
        if (queries.size() == 1) {
            ImageSearchResult r = tavily.searchImages(queries.get(0), maxResults);
            return new Outcome(ImageFusion.fuse(query, List.of(r)), queries, List.of());
        }
        ExecutorService pool = Executors.newFixedThreadPool(queries.size());
        try {
            List<Future<ImageSearchResult>> futures = new ArrayList<>();
            for (String q : queries) futures.add(pool.submit(() -> tavily.searchImages(q, maxResults)));
            List<ImageSearchResult> results = new ArrayList<>();
            List<String> used = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            for (int i = 0; i < queries.size(); i++) {
                try {
                    ImageSearchResult r = futures.get(i).get();
                    if (r != null) {
                        results.add(r);
                        used.add(queries.get(i));
                    } else if (i == 0) {
                        throw new TavilySearchService.SearchException("搜尋服務沒有回傳結果，請稍後重試。");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new TavilySearchService.SearchException("搜尋已中斷，請重試。");
                } catch (java.util.concurrent.ExecutionException e) {
                    Throwable cause = e.getCause();
                    if (i == 0) {
                        if (cause instanceof TavilySearchService.SearchException se) throw se;
                        if (cause instanceof RuntimeException re) throw re;
                        throw new TavilySearchService.SearchException("搜尋連線逾時或回應異常，請檢查網路後重試。");
                    }
                    warnings.add("補充查詢「" + queries.get(i) + "」失敗，已略過");
                }
            }
            return new Outcome(ImageFusion.fuse(query, results), used, warnings);
        } finally {
            pool.shutdownNow();
        }
    }
}
