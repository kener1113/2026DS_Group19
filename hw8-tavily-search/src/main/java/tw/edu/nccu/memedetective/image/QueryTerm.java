package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 重排用的一個查詢「概念」。同一個概念的不同寫法（例如 白貓 / white cat、蛤 / huh）只算一次，
 * 避免中文描述因為沒有英文翻譯而被扣分，或同一件事被重複計分。
 *
 * @param term         主要寫法（使用者輸入的詞，或相關詞本身）
 * @param variants     字典提供的其他寫法（翻譯、同義詞）；只靠這些寫法命中時分數打折 {@link QueryExpander#EXPANSION_WEIGHT}
 * @param baseWeight   使用者輸入的概念為 1；字典「相關詞」概念為 {@link QueryExpander#EXPANSION_WEIGHT}
 * @param expandedFrom 相關詞概念的來源詞；使用者輸入的概念為空字串
 * @param idf          依候選池計算的 IDF（df = 任一寫法出現的候選數）；計算前為 1，候選中都沒有時為 0
 */
public record QueryTerm(String term, List<String> variants, double baseWeight, String expandedFrom, double idf) {
    public QueryTerm {
        variants = List.copyOf(variants);
    }

    public boolean isExpansion() {
        return !expandedFrom.isEmpty();
    }

    public double weight() {
        return baseWeight * idf;
    }

    QueryTerm withIdf(double newIdf) {
        return new QueryTerm(term, variants, baseWeight, expandedFrom, newIdf);
    }
}
