package tw.edu.nccu.memedetective.image;

/**
 * 重排用的一個查詢詞。
 *
 * @param term       詞
 * @param baseWeight 使用者原本輸入的詞為 1；字典擴充詞為 {@link QueryExpander#EXPANSION_WEIGHT}
 * @param expandedFrom 擴充詞的來源詞（原始詞為空字串），用來在頁面上說明每個詞從哪裡來
 * @param idf        依候選池計算的 IDF；計算前為 1
 */
public record QueryTerm(String term, double baseWeight, String expandedFrom, double idf) {
    public boolean isExpansion() {
        return !expandedFrom.isEmpty();
    }

    public double weight() {
        return baseWeight * idf;
    }

    QueryTerm withIdf(double newIdf) {
        return new QueryTerm(term, baseWeight, expandedFrom, newIdf);
    }
}
