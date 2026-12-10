package tw.edu.nccu.memedetective.image;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import tw.edu.nccu.memedetective.ranking.EmojiCatalog;
import tw.edu.nccu.memedetective.ranking.KaomojiCatalog;
import tw.edu.nccu.memedetective.ranking.KeywordCounter;
import tw.edu.nccu.memedetective.ranking.QueryTerms;

/**
 * 把使用者的描述轉成查詢概念（Query Expansion），三個人工整理、可檢查的 HashMap 字典：
 * <ul>
 *   <li>SPLIT：沒有空格的複合詞拆成部分，例如 七彩背景 → 七彩、背景（使用者其實輸入了兩個概念，權重各 1）。</li>
 *   <li>VARIANTS：同一概念的其他寫法（跨語系英文橋接、同義詞），例如 白貓 → white cat、猫/고양이 → cat。只靠這些寫法命中時打 0.5 折。</li>
 *   <li>RELATED：相關但不同的詞，例如 this is fine → dog、fire，各自成為權重 0.5 的概念。</li>
 * </ul>
 * 字典不是模型產生；之後 Stage 4 會改由搜尋結果推導新詞。
 */
public final class QueryExpander {
    public static final double EXPANSION_WEIGHT = 0.5;
    /** 格式／領域輔助詞（如「梗圖」「meme」「ミーム」「짤」「мем」）與主題詞同時出現時的基礎權重，避免壓過主題詞。 */
    public static final double GENRE_WEIGHT = QueryTerms.GENRE_WEIGHT;

    static final Set<String> GENRE_TERMS = QueryTerms.GENRE_TERMS;

    public static final Set<String> STOPWORDS = QueryTerms.STOPWORDS;

    static final Map<String, List<String>> SPLIT = new HashMap<>();
    static final Map<String, List<String>> VARIANTS = new HashMap<>();
    static final Map<String, List<String>> RELATED = new HashMap<>();

    static {
        split("七彩背景", "七彩", "背景");
        split("彩虹背景", "彩虹", "背景");
        split("蛤貓", "白貓", "蛤");
        // 中 ↔ 英
        variants("蛤", "huh");
        variants("白貓", "white cat");
        variants("貓", "cat");
        variants("貓咪", "cat");
        variants("七彩", "rainbow", "colorful");
        variants("彩虹", "rainbow");
        variants("背景", "background");
        variants("狗", "dog");
        variants("火", "fire");
        variants("著火", "fire");
        variants("梗圖", "meme");
        variants("迷因", "meme");
        variants("meme", "梗圖");
        variants("麥克風", "microphone");
        variants("唱歌", "singing");
        variants("林俊傑", "jj lin");
        variants("jj lin", "林俊傑");
        variants("國立政治大學", "政大", "nccu");
        variants("政大", "國立政治大學", "nccu");
        // Hybrid A+ 跨語系英文原圖橋接（日／韓／歐／俄 → 英文圖說與 KnowYourMeme）
        variants("猫", "cat");
        variants("ねこ", "ネコ", "cat");
        variants("ネコ", "ねこ", "cat");
        variants("犬", "dog");
        variants("いぬ", "dog");
        variants("面白い", "funny");
        variants("おもしろ", "funny");
        variants("ミーム", "meme");
        variants("ネタ画像", "meme");
        variants("고양이", "cat");
        variants("강아지", "dog");
        variants("웃긴", "funny");
        variants("우는", "crying");
        variants("밈", "meme");
        variants("짤", "짤방", "meme");
        variants("짤방", "짤", "meme");
        variants("chat", "cat");
        variants("drôle", "drole", "funny");
        variants("drole", "drôle", "funny");
        variants("mème", "meme");
        variants("mèmes", "memes", "meme");
        variants("gato", "cat");
        variants("gracioso", "funny");
        variants("katze", "cat");
        variants("lustig", "funny");
        variants("кот", "cat");
        variants("кошка", "cat");
        variants("смешной", "funny");
        variants("мем", "мемы", "meme");
        variants("мемы", "мем", "meme");
        related("this is fine", "dog", "fire");
        related("fine", "dog", "fire");
    }

    private QueryExpander() {}

    private static void split(String key, String... v) { SPLIT.put(KeywordCounter.normalize(key), List.of(v)); }

    private static void variants(String key, String... v) { VARIANTS.put(KeywordCounter.normalize(key), List.of(v)); }

    private static void related(String key, String... v) { RELATED.put(KeywordCounter.normalize(key), List.of(v)); }

    /** 去除詞首尾標點（保留詞中冒號、連字號與撇號，例如 Re:Zero、cat-like、don't）。 */
    public static String stripEdgePunctuation(String token) {
        return QueryTerms.stripEdgePunctuation(token);
    }

    /** 針對無空格日文混合詞（如「猫ミーム面白い」），沿片假名區塊自然切分成子概念（「猫」「ミーム」「面白い」）。 */
    static List<String> segmentMixedScript(String token) {
        return QueryTerms.segmentMixedScript(token, t -> SPLIT.containsKey(t) || VARIANTS.containsKey(t));
    }

    public static List<QueryTerm> expand(String query) {
        String normalizedQuery = KeywordCounter.normalize(query);
        List<String> tokens = new ArrayList<>();
        for (KaomojiCatalog.Segment seg : KaomojiCatalog.segment(normalizedQuery)) {
            if (seg.kaomoji()) {
                if (!seg.text().isEmpty()) tokens.add(seg.text());
                continue;
            }
            for (String rawToken : EmojiCatalog.tokenizePreservingEmoji(seg.text())) {
                if (EmojiCatalog.hasEmoji(rawToken)) {
                    String canonicalEmoji = EmojiCatalog.canonicalKey(rawToken);
                    if (!canonicalEmoji.isEmpty()) tokens.add(canonicalEmoji);
                    continue;
                }
                String token = stripEdgePunctuation(rawToken);
                if (token.isEmpty() || STOPWORDS.contains(token.toLowerCase(Locale.ROOT))) continue;
                List<String> splitParts = SPLIT.containsKey(token) ? SPLIT.get(token) : segmentMixedScript(token);
                for (String part : splitParts) {
                    String normPart = KeywordCounter.normalize(part);
                    if (!normPart.isEmpty() && !STOPWORDS.contains(normPart)) tokens.add(normPart);
                }
            }
        }
        if (tokens.isEmpty() && !normalizedQuery.isEmpty()) tokens.add(normalizedQuery);

        boolean hasTopic = tokens.stream().anyMatch(t -> !isGenreTerm(t));
        Map<String, QueryTerm> concepts = new LinkedHashMap<>();
        for (String t : tokens) {
            double bw = hasTopic && isGenreTerm(t) ? GENRE_WEIGHT : 1.0;
            concepts.putIfAbsent(t, new QueryTerm(t, variantsFor(t), bw, "", 1.0));
        }
        List<String> relatedKeys = new ArrayList<>(tokens);
        if (RELATED.containsKey(normalizedQuery)) relatedKeys.add(0, normalizedQuery);
        for (String key : relatedKeys) {
            for (String r : RELATED.getOrDefault(key, List.of())) {
                String n = KeywordCounter.normalize(r);
                if (isCovered(concepts, n)) continue;
                concepts.put(n, new QueryTerm(n, variantsFor(n), EXPANSION_WEIGHT, key, 1.0));
            }
        }
        return new ArrayList<>(concepts.values());
    }

    private static final String CJK_PARTICLES = "啦啊喔哦呀耶咧嗎呢吧了欸誒";

    /** 取得詞彙變體：整合人工字典、顏文字與 Emoji 語意中英別名、以及中文語氣詞詞幹（如「發瘋啦」→「發瘋」）。 */
    private static List<String> variantsFor(String term) {
        List<String> out = new ArrayList<>(normalizedList(VARIANTS.get(term)));
        if (term != null && KaomojiCatalog.lookup(term).isPresent()) {
            for (String v : KaomojiCatalog.variantsFor(term)) {
                if (!out.contains(v)) out.add(v);
            }
        } else if (term != null && EmojiCatalog.hasEmoji(term)) {
            for (String v : EmojiCatalog.variantsFor(term)) {
                if (!out.contains(v)) out.add(v);
            }
        }
        if (term != null && term.length() >= 3) {
            char last = term.charAt(term.length() - 1);
            if (CJK_PARTICLES.indexOf(last) >= 0) {
                String stem = term.substring(0, term.length() - 1);
                boolean allHan = stem.codePoints().allMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN);
                if (allHan && !out.contains(stem)) out.add(stem);
            }
        }
        return List.copyOf(out);
    }

    public static boolean isGenreTerm(String term) {
        return QueryTerms.isGenreTerm(term);
    }

    private static boolean isCovered(Map<String, QueryTerm> concepts, String term) {
        if (concepts.containsKey(term)) return true;
        return concepts.values().stream().anyMatch(c -> c.variants().contains(term));
    }

    private static List<String> normalizedList(List<String> in) {
        if (in == null) return List.of();
        return in.stream().map(KeywordCounter::normalize).toList();
    }
}
