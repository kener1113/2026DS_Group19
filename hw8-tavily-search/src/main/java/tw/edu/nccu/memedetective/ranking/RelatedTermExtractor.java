package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stage 4：從排名前面的網頁推導相關關鍵字。
 *
 * <p>想法：真正相關的詞會「在多個高分網頁都出現，但在低分網頁比較少出現」。
 * 對每個候選詞算 df（出現在幾個網頁），用 HashMap 統計：
 * <pre>score = df_top / |top| − df_rest / |rest|</pre>
 * 同分再比在高分網頁出現的總次數。只在一個高分網頁出現的詞不列入（避免單一網頁的雜訊）。
 *
 * <p>候選詞：英文單字（非停用詞）與相鄰兩個英文單字；
 * 中文取連續漢字的 2～4 字片段，再去掉「被更長片段完全涵蓋」的短片段（df 相同時留長的）。
 */
public final class RelatedTermExtractor {
    private RelatedTermExtractor() {}

    public record RelatedTerm(String term, int topDf, int restDf, int topCount, double score) {}

    private static final Pattern WORD = Pattern.compile("[a-z][a-z0-9'\\-]+");
    private static final Pattern HAN = Pattern.compile("\\p{IsHan}{2,}");
    /** 中文片段開頭或結尾若是這些虛字，多半跨了詞的邊界。 */
    private static final String CJK_EDGE = "的了是在和與也就都而及或之這那一不有我你他她它們個為到被把讓給從對很又再還要會能可以於其此";
    static final Set<String> STOPWORDS = Set.of(
            "is", "in", "on", "at", "to", "of", "by", "an", "as", "it", "be", "or", "if", "we", "he", "me", "my", "no",
            "so", "up", "do", "us", "am", "go", "ok", "vs", "id", "re", "ll", "ve", "s", "t", "a", "i",
            "the", "and", "for", "are", "was", "were", "but", "not", "you", "your", "with", "this", "that", "these", "those",
            "from", "have", "has", "had", "will", "would", "can", "could", "should", "all", "any", "more", "most", "some",
            "what", "when", "where", "which", "who", "why", "how", "about", "into", "out", "over", "than", "then", "there",
            "their", "they", "them", "its", "our", "his", "her", "she", "him", "one", "two", "also", "just", "only", "very",
            "like", "get", "got", "here", "been", "being", "did", "does", "doing", "each", "other", "such", "own", "same",
            "many", "much", "may", "might", "use", "used", "new", "via", "per", "www", "com", "http", "https", "html",
            "login", "sign", "log", "menu", "home", "search", "share", "cookie", "cookies", "privacy", "policy", "terms",
            "copyright", "rights", "reserved", "click", "read", "view", "next", "previous", "page", "post", "posts",
            "comment", "comments", "reply", "follow", "subscribe", "download", "upload", "account", "advertisement");

    /**
     * @param top       排名前面的網頁文字
     * @param rest      其餘（排名較後）的網頁文字，可為空
     * @param queryTerms 查詢本身的詞，結果中不會出現（也不會出現包含它們的詞）
     */
    public static List<RelatedTerm> extract(List<String> top, List<String> rest, Collection<String> queryTerms, int limit) {
        if (top.isEmpty()) return List.of();
        Set<String> query = new HashSet<>();
        for (String q : queryTerms) {
            String n = KeywordCounter.normalize(q).strip();
            if (!n.isEmpty()) query.add(n);
        }
        Map<String, int[]> topStats = new HashMap<>(); // term → [df, 總次數]
        for (String t : top) count(t, topStats);
        Map<String, int[]> restStats = new HashMap<>();
        for (String t : rest) count(t, restStats);

        int minDf = top.size() >= 2 ? 2 : 1;
        // 較短的詞若被更長的候選詞包含、而且出現的網頁數一樣，代表它只是長詞的一部分（「蛤貓」vs「蛤貓梗」）。
        // 先把每個候選詞的所有子詞登記「被包含時的最大 df」，避免兩兩比對。
        Map<String, Integer> coveredDf = new HashMap<>();
        for (var e : topStats.entrySet()) {
            if (e.getValue()[0] < minDf) continue;
            for (String part : parts(e.getKey())) coveredDf.merge(part, e.getValue()[0], Math::max);
        }
        List<RelatedTerm> out = new ArrayList<>();
        for (var e : topStats.entrySet()) {
            String term = e.getKey();
            int df = e.getValue()[0];
            if (df < minDf || overlapsQuery(term, query)) continue;
            if (coveredDf.getOrDefault(term, 0) == df) continue;
            int restDf = restStats.containsKey(term) ? restStats.get(term)[0] : 0;
            double score = (double) df / top.size() - (rest.isEmpty() ? 0 : (double) restDf / rest.size());
            if (score <= 0) continue;
            out.add(new RelatedTerm(term, df, restDf, e.getValue()[1], score));
        }
        out.sort(Comparator.comparingDouble(RelatedTerm::score).reversed()
                .thenComparing(Comparator.comparingInt(RelatedTerm::topCount).reversed())
                .thenComparing(RelatedTerm::term));
        return out.size() > limit ? List.copyOf(out.subList(0, limit)) : List.copyOf(out);
    }

    /** 一個網頁裡出現的候選詞：每個詞 df 只加 1，次數照實累加。 */
    static void count(String text, Map<String, int[]> stats) {
        Map<String, Integer> local = new HashMap<>();
        String norm = KeywordCounter.normalize(text == null ? "" : text);
        String prev = null;
        Matcher w = WORD.matcher(norm);
        int prevEnd = -1;
        while (w.find()) {
            String word = w.group();
            boolean ok = !STOPWORDS.contains(word) && !word.matches(".*\\d.*");
            if (ok) {
                local.merge(word, 1, Integer::sum);
                // 只有中間只隔空白時才算相鄰
                if (prev != null && norm.substring(prevEnd, w.start()).isBlank()) local.merge(prev + " " + word, 1, Integer::sum);
                prev = word;
            } else {
                prev = null;
            }
            prevEnd = w.end();
        }
        Matcher h = HAN.matcher(norm);
        while (h.find()) {
            String run = h.group();
            for (int n = 2; n <= 4; n++) {
                for (int i = 0; i + n <= run.length(); i++) {
                    String g = run.substring(i, i + n);
                    if (CJK_EDGE.indexOf(g.charAt(0)) >= 0 || CJK_EDGE.indexOf(g.charAt(n - 1)) >= 0) continue;
                    local.merge(g, 1, Integer::sum);
                }
            }
        }
        for (var e : local.entrySet()) {
            int[] s = stats.computeIfAbsent(e.getKey(), k -> new int[2]);
            s[0]++;
            s[1] += e.getValue();
        }
    }

    /**
     * 和查詢重複的詞不算「相關詞」。中文：互相包含就排除（單字查詢如「蛤」只排除完全相同，
     * 否則「蛤貓」這種有用的詞也會被排掉）。英文以單字為單位：查詢 cat 不會排除 category。
     */
    static boolean overlapsQuery(String term, Set<String> query) {
        for (String q : query) {
            if (term.equals(q)) return true;
            if (isHan(term)) {
                if (q.contains(term) || (q.length() >= 2 && term.contains(q))) return true;
            } else {
                List<String> words = List.of(term.split(" "));
                List<String> qWords = List.of(q.split(" "));
                if (words.contains(q) || qWords.containsAll(words)) return true;
            }
        }
        return false;
    }

    /** 一個詞的「較短組成部分」：中文為長度 ≥ 2 的真子字串，英文片語為各個單字。 */
    private static List<String> parts(String term) {
        List<String> out = new ArrayList<>();
        if (isHan(term)) {
            for (int n = 2; n < term.length(); n++)
                for (int i = 0; i + n <= term.length(); i++) out.add(term.substring(i, i + n));
        } else if (term.contains(" ")) {
            out.addAll(List.of(term.split(" ")));
        }
        return out;
    }

    private static boolean isHan(String s) {
        return !s.isEmpty() && Character.UnicodeScript.of(s.codePointAt(0)) == Character.UnicodeScript.HAN;
    }
}
