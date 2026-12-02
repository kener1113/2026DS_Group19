package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 一次圖片搜尋的結果與統計，讓頁面能誠實顯示「有幾筆結果、其中幾筆有圖、頂層無來源圖片有幾張」。
 */
public record ImageSearchResult(String query, List<ImageCandidate> candidates, int resultCount,
                                int resultsWithImages, int topLevelImagesWithoutSource, int skippedUnsafeUrls) {
}
