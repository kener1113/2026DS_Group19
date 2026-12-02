package tw.edu.nccu.memedetective.image;

import java.util.List;

/** 一次圖片重排的完整結果：用到的查詢詞（含 IDF）、係數、來源頁抓取統計與排序後的圖片。 */
public record ImageRanking(String query, List<QueryTerm> terms, double lambda, double mu, double noisePenalty,
                           int sourcePagesFetched, int sourcePagesFailed, List<RankedImage> images) {

    /** 重排後名次往前移的圖片數。 */
    public long movedUp() {
        return images.stream().filter(i -> i.rankChange() > 0).count();
    }
}
