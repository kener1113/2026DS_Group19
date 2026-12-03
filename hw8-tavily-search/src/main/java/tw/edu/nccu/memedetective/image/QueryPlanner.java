package tw.edu.nccu.memedetective.image;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 把使用者的一個查詢展開成最多 3 個搜尋查詢，再由 {@link ImageFusion} 用 RRF 合併結果：
 * <ol>
 *   <li>原查詢（一定排第一，使用者說什麼就搜什麼）。</li>
 *   <li>別名表命中時：該梗的英文標準名稱＋ meme（例：黑人問號 → Confused Nick Young meme）。</li>
 *   <li>查詢裡沒有「梗圖／meme」字樣時：補上一個（中文補「梗圖」，其他補 meme）。</li>
 * </ol>
 * 多搜幾次的目的是讓正確的圖進入候選池：同一個梗，中文和英文的搜尋結果常常差很多。
 */
public final class QueryPlanner {
    public static final int MAX_QUERIES = 3;

    private QueryPlanner() {}

    public static List<String> plan(String query) {
        return plan(query, MAX_QUERIES);
    }

    public static List<String> plan(String query, int max) {
        String original = query == null ? "" : query.strip();
        List<String> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        add(out, seen, original, max);
        var matches = MemeAliases.find(original);
        if (!matches.isEmpty()) add(out, seen, matches.get(0).entry().englishName() + " meme", max);
        if (!original.isEmpty() && !MemeAliases.mentionsMeme(original)) {
            add(out, seen, original + (hasHan(original) ? " 梗圖" : " meme"), max);
        }
        if (!matches.isEmpty()) add(out, seen, matches.get(0).entry().englishName() + " meme template", max);
        return List.copyOf(out);
    }

    private static void add(List<String> out, Set<String> seen, String q, int max) {
        if (q.isBlank() || out.size() >= max) return;
        if (seen.add(q.toLowerCase(Locale.ROOT).replaceAll("\\s+", " "))) out.add(q);
    }

    private static boolean hasHan(String s) {
        return s.codePoints().anyMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN);
    }
}
