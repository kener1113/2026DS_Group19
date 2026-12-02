package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 一次圖片搜尋的結果與統計，讓頁面能誠實顯示「幾筆結果、其中幾筆網頁有附圖、頂層圖片有幾張、有幾張找得到來源頁」。
 */
public record ImageSearchResult(String query, List<ImageCandidate> candidates, int resultCount,
                                int resultsWithImages, int topLevelImages, int skippedUnsafeUrls) {

    public long withSource() {
        return candidates.stream().filter(ImageCandidate::hasSource).count();
    }
}
