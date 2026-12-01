package tw.edu.nccu.memedetective.ranking;

/**
 * 某一個網頁中，某一個關鍵字的實際出現次數。count 是整數次數，不是布林值，也沒有封頂。
 */
public record KeywordMatch(Keyword keyword, int count) {
    public KeywordMatch {
        if (count < 0) throw new IllegalArgumentException("count 不可為負數");
    }

    /** 分數貢獻 = count(k,p) × weight(k)。 */
    public double contribution() {
        return count * keyword.weight();
    }
}
