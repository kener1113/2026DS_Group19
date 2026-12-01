package tw.edu.nccu.memedetective.ranking;

/**
 * 使用者指定的關鍵字與權重（Proposal 3.3 的 k 與 weight(k)）。
 */
public record Keyword(String term, double weight) {
    public Keyword {
        if (term == null || term.isBlank()) throw new IllegalArgumentException("關鍵字不可為空白");
        if (!Double.isFinite(weight) || weight <= 0) throw new IllegalArgumentException("權重必須是正數：" + term);
        term = term.strip();
    }
}
