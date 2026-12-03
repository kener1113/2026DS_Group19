package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 把「cat:2, woman:2, meme」這類輸入轉成 Keyword 清單。沒寫權重的關鍵字權重為 1。
 * 以逗號、頓號或換行分隔；同一個關鍵字重複出現時保留最後一次的權重。
 */
public final class KeywordParser {
    public static final int MAX_KEYWORDS = 10;
    public static final int MAX_TERM_LENGTH = 50;

    private KeywordParser() {}

    public static List<Keyword> parse(String input) {
        Map<String, Keyword> map = new LinkedHashMap<>();
        if (input == null) return List.of();
        for (String part : input.split("[,，、\\n]")) {
            String p = part.strip();
            if (p.isEmpty()) continue;
            String term = p;
            double weight = 1;
            int colon = Math.max(p.lastIndexOf(':'), p.lastIndexOf('：'));
            if (colon > 0) {
                term = p.substring(0, colon).strip();
                try {
                    weight = Double.parseDouble(p.substring(colon + 1).strip());
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("無法讀取權重：" + p);
                }
            }
            if (term.codePointCount(0, term.length()) > MAX_TERM_LENGTH) {
                throw new IllegalArgumentException("單一關鍵字請勿超過 " + MAX_TERM_LENGTH + " 個字");
            }
            Keyword k = new Keyword(term, weight);
            map.put(KeywordCounter.normalize(k.term()), k);
        }
        if (map.size() > MAX_KEYWORDS) throw new IllegalArgumentException("關鍵字最多 " + MAX_KEYWORDS + " 個");
        return new ArrayList<>(map.values());
    }
}
