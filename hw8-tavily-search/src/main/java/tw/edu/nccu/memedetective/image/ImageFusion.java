package tw.edu.nccu.memedetective.image;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reciprocal Rank Fusion（RRF）：把多個查詢各自的圖片排名合併成一份。
 * <pre>score(圖) = Σ 1 / (60 + 該圖在第 i 個查詢的名次)</pre>
 * 只看名次、不看各查詢的分數，所以不同查詢的結果不用先做分數正規化；
 * 被多個查詢同時找到的圖會自然排前面（共識），只被某一個查詢排很前面的也不會被淹沒。
 * 60 是 RRF 原論文的常數，用來避免第 1 名與第 2 名差距過大。
 */
public final class ImageFusion {
    public static final int K = 60;

    /** @param foundIn 圖片網址（候選的 imageUrl）→ 有幾個查詢找到這張圖 */
    public record Fused(ImageSearchResult result, Map<String, Integer> foundIn) {}

    private ImageFusion() {}

    /** lists 的第一個必須是原查詢的結果；只有一個結果時原樣回傳，不改順序。 */
    public static Fused fuse(String originalQuery, List<ImageSearchResult> lists) {
        if (lists.size() == 1) {
            Map<String, Integer> one = new HashMap<>();
            lists.get(0).candidates().forEach(c -> one.put(c.imageUrl(), 1));
            return new Fused(lists.get(0), one);
        }
        // 1. 每個查詢中，每張圖（以正規化網址為準）的最佳名次
        Map<String, double[]> score = new HashMap<>();      // key → [RRF 分數, 找到的查詢數, 最佳名次]
        List<Map<String, Integer>> bestRank = new ArrayList<>();
        for (ImageSearchResult r : lists) {
            Map<String, Integer> m = new HashMap<>();
            int pos = 0;
            for (ImageCandidate c : r.candidates()) {
                pos++;
                m.merge(ImageCandidate.normalize(c.imageUrl()), pos, Math::min);
            }
            bestRank.add(m);
        }
        for (Map<String, Integer> m : bestRank) {
            for (var e : m.entrySet()) {
                double[] s = score.computeIfAbsent(e.getKey(), k -> new double[] {0, 0, Integer.MAX_VALUE});
                s[0] += 1.0 / (K + e.getValue());
                s[1]++;
                s[2] = Math.min(s[2], e.getValue());
            }
        }
        // 2. 候選：同一張圖在不同查詢找到時，優先用有來源頁的那一筆；不同來源頁各自保留（跟單查詢時一致）
        Map<String, ImageCandidate> chosen = new LinkedHashMap<>();
        Map<String, Integer> firstSeen = new HashMap<>();
        int order = 0;
        for (ImageSearchResult r : lists) {
            for (ImageCandidate c : r.candidates()) {
                String img = ImageCandidate.normalize(c.imageUrl());
                String pair = c.pairKey();
                ImageCandidate old = chosen.get(pair);
                if (old == null) {
                    chosen.put(pair, c);
                    firstSeen.put(pair, order++);
                }
            }
        }
        // 沒有來源頁的候選，若同一張圖在別的查詢找到了來源頁，就不要重複列出
        Map<String, Boolean> hasSourced = new HashMap<>();
        for (ImageCandidate c : chosen.values()) {
            if (c.hasSource()) hasSourced.put(ImageCandidate.normalize(c.imageUrl()), true);
        }
        List<ImageCandidate> merged = new ArrayList<>();
        for (ImageCandidate c : chosen.values()) {
            if (!c.hasSource() && hasSourced.containsKey(ImageCandidate.normalize(c.imageUrl()))) continue;
            merged.add(c);
        }
        // 3. 依 RRF 分數排序；同分比最佳名次，再比第一次出現的順序
        merged.sort(Comparator
                .comparingDouble((ImageCandidate c) -> score.get(ImageCandidate.normalize(c.imageUrl()))[0]).reversed()
                .thenComparingDouble(c -> score.get(ImageCandidate.normalize(c.imageUrl()))[2])
                .thenComparingInt(c -> firstSeen.get(c.pairKey())));
        List<ImageCandidate> out = new ArrayList<>();
        Map<String, Integer> foundIn = new HashMap<>();
        for (int i = 0; i < merged.size(); i++) {
            ImageCandidate c = merged.get(i);
            out.add(new ImageCandidate(c.imageUrl(), c.sourcePageUrl(), c.sourceTitle(), c.apiDescription(), i + 1,
                    c.resultRank(), originalQuery, c.origin(), c.sourceEvidence()));
            foundIn.put(c.imageUrl(), (int) score.get(ImageCandidate.normalize(c.imageUrl()))[1]);
        }
        // 4. 統計：各查詢加總；結果網頁依網址去重
        int resultCount = 0, withImages = 0, topLevel = 0, skipped = 0;
        Map<String, ImageSearchResult.ResultPage> pages = new LinkedHashMap<>();
        for (ImageSearchResult r : lists) {
            resultCount += r.resultCount();
            withImages += r.resultsWithImages();
            topLevel += r.topLevelImages();
            skipped += r.skippedUnsafeUrls();
            for (var p : r.resultPages()) pages.putIfAbsent(ImageCandidate.normalize(p.url()), p);
        }
        ImageSearchResult result = new ImageSearchResult(originalQuery, List.copyOf(out), resultCount, withImages, topLevel,
                skipped, new ArrayList<>(pages.values()));
        return new Fused(result, foundIn);
    }
}
