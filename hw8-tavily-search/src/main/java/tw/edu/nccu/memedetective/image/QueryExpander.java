package tw.edu.nccu.memedetective.image;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import tw.edu.nccu.memedetective.ranking.KeywordCounter;

/**
 * 把使用者的描述拆成查詢詞，並用可追溯的 HashMap 字典加上中英對照與梗名同義詞（Query Expansion）。
 *
 * <p>使用者原本輸入的詞權重 1，擴充詞權重 0.5，避免擴充詞蓋過使用者真正記得的內容。
 * 字典是人工整理、可檢查的對照表，不是模型產生；之後 Stage 4 會改由搜尋結果推導新詞。
 */
public final class QueryExpander {
    public static final double EXPANSION_WEIGHT = 0.5;

    static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "be", "this", "that", "it", "its", "of", "in", "on", "at",
            "to", "for", "and", "or", "with", "by", "from", "as", "what", "how", "why", "的", "了");

    /** 詞 → 擴充詞。key 一律為正規化（小寫、NFKC）後的形式。 */
    static final Map<String, List<String>> DICTIONARY = new HashMap<>();

    static {
        put("蛤", "huh");
        put("蛤貓", "huh cat", "白貓", "蛤");
        put("白貓", "white cat");
        put("貓", "cat");
        put("貓咪", "cat");
        put("七彩", "rainbow", "colorful");
        put("彩虹", "rainbow");
        put("背景", "background");
        put("七彩背景", "七彩", "背景", "rainbow", "colorful background");
        put("狗", "dog");
        put("火", "fire");
        put("著火", "fire");
        put("梗圖", "meme");
        put("迷因", "meme");
        put("meme", "梗圖");
        put("this is fine", "dog", "fire");
        put("麥克風", "microphone");
        put("唱歌", "singing");
        put("林俊傑", "jj lin");
        put("jj lin", "林俊傑");
    }

    private QueryExpander() {}

    private static void put(String key, String... values) {
        DICTIONARY.put(KeywordCounter.normalize(key), List.of(values));
    }

    /** 回傳原始詞（依輸入順序）與擴充詞；同一個詞只出現一次，原始詞優先。 */
    public static List<QueryTerm> expand(String query) {
        Map<String, QueryTerm> terms = new LinkedHashMap<>();
        String normalizedQuery = KeywordCounter.normalize(query);
        List<String> originals = new ArrayList<>();
        for (String token : normalizedQuery.split(" ")) {
            if (token.isEmpty() || STOPWORDS.contains(token.toLowerCase(Locale.ROOT))) continue;
            originals.add(token);
        }
        if (originals.isEmpty() && !normalizedQuery.isEmpty()) originals.add(normalizedQuery);
        for (String t : originals) terms.putIfAbsent(t, new QueryTerm(t, 1.0, "", 1.0));
        // 多字詞片語（例如 this is fine）整句比對字典
        List<String> keys = new ArrayList<>(originals);
        if (DICTIONARY.containsKey(normalizedQuery) && !keys.contains(normalizedQuery)) keys.add(normalizedQuery);
        for (String key : keys) {
            for (String e : DICTIONARY.getOrDefault(key, List.of())) {
                String n = KeywordCounter.normalize(e);
                terms.putIfAbsent(n, new QueryTerm(n, EXPANSION_WEIGHT, key, 1.0));
            }
        }
        return new ArrayList<>(terms.values());
    }
}
