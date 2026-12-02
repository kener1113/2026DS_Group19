package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 一次圖片搜尋的結果與統計，讓頁面能誠實顯示「幾筆結果、其中幾筆網頁有附圖、頂層圖片有幾張、有幾張找得到來源頁」。
 * resultPages 是所有搜尋結果網頁（不論有沒有附圖），供來源頁對應與之後的分析使用。
 */
public record ImageSearchResult(String query, List<ImageCandidate> candidates, int resultCount,
                                int resultsWithImages, int topLevelImages, int skippedUnsafeUrls,
                                List<ResultPage> resultPages) {

    public record ResultPage(String url, String title, int rank) {}

    public ImageSearchResult {
        resultPages = resultPages == null ? List.of() : List.copyOf(resultPages);
    }

    public ImageSearchResult(String query, List<ImageCandidate> candidates, int resultCount,
                             int resultsWithImages, int topLevelImages, int skippedUnsafeUrls) {
        this(query, candidates, resultCount, resultsWithImages, topLevelImages, skippedUnsafeUrls, List.of());
    }

    public long withSource() {
        return candidates.stream().filter(ImageCandidate::hasSource).count();
    }
}
