package tw.edu.nccu.memedetective.image;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tw.edu.nccu.memedetective.ranking.KeywordCounter;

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
    public static final double GENRE_WEIGHT = 0.25;

    static final Set<String> GENRE_TERMS = Set.of(
            "梗圖", "迷因", "表情包", "貼圖", "meme", "memes", "gif",
            "ミーム", "ネタ画像", "コラ画像", "クソコラ",
            "밈", "짤", "짤방",
            "мем", "мемы", "mème", "mèmes", "momo", "momos", "plantilla");

    public static final Set<String> STOPWORDS = Set.of(
            // English
            "a", "an", "the", "is", "are", "was", "be", "this", "that", "it", "its", "of", "in", "on", "at",
            "to", "for", "and", "or", "with", "by", "from", "as", "what", "how", "why",
            // Chinese
            "的", "了",
            // Japanese particles
            "の", "は", "が", "を", "に", "で", "と", "も", "や", "か", "へ",
            // Korean particles
            "은", "는", "이", "가", "을", "를", "의", "에", "에서", "도", "만",
            // French
            "le", "la", "les", "de", "du", "des", "et", "en", "ou", "un", "une", "pour", "par", "sur", "avec", "dans", "est",
            // Spanish
            "el", "los", "las", "del", "y", "o", "por", "para", "con", "se", "que", "es", "su",
            // German
            "der", "die", "das", "und", "zu", "den", "von", "mit", "ist", "für", "auf", "ein", "eine", "im",
            // Russian
            "и", "в", "во", "не", "на", "с", "со", "что", "это", "как", "по", "к", "но", "из", "для");

    private static final Pattern EDGE_PUNCT = Pattern.compile("^[\\p{P}\\p{S}]+|[\\p{P}\\p{S}]+$");
    private static final Pattern KATAKANA_RUN = Pattern.compile("[\\p{IsKatakana}ー]{2,}");
    private static final Pattern HAS_HAN = Pattern.compile("\\p{IsHan}");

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
        if (token == null) return "";
        String cleaned = EDGE_PUNCT.matcher(token.strip()).replaceAll("");
        return cleaned.isEmpty() ? token.strip() : cleaned;
    }

    /** 針對無空格日文混合詞（如「猫ミーム面白い」），沿片假名區塊自然切分成子概念（「猫」「ミーム」「面白い」）。 */
    static List<String> segmentMixedScript(String token) {
        if (token.length() < 4 || SPLIT.containsKey(token) || VARIANTS.containsKey(token)) return List.of(token);
        if (!HAS_HAN.matcher(token).find()) return List.of(token);
        Matcher m = KATAKANA_RUN.matcher(token);
        if (!m.find()) return List.of(token);
        List<String> parts = new ArrayList<>();
        int pos = 0;
        do {
            if (m.start() > pos) {
                String before = token.substring(pos, m.start()).strip();
                if (!before.isEmpty()) parts.add(before);
            }
            parts.add(m.group());
            pos = m.end();
        } while (m.find());
        if (pos < token.length()) {
            String tail = token.substring(pos).strip();
            if (!tail.isEmpty()) parts.add(tail);
        }
        return parts.size() > 1 ? parts : List.of(token);
    }

    public static List<QueryTerm> expand(String query) {
        String normalizedQuery = KeywordCounter.normalize(query);
        List<String> tokens = new ArrayList<>();
        for (String rawToken : normalizedQuery.split(" ")) {
            String token = stripEdgePunctuation(rawToken);
            if (token.isEmpty() || STOPWORDS.contains(token.toLowerCase(Locale.ROOT))) continue;
            List<String> splitParts = SPLIT.containsKey(token) ? SPLIT.get(token) : segmentMixedScript(token);
            for (String part : splitParts) {
                String normPart = KeywordCounter.normalize(part);
                if (!normPart.isEmpty() && !STOPWORDS.contains(normPart)) tokens.add(normPart);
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

    /** 取得詞彙變體：除人工字典外，長度 ≥ 3 且以中文語氣詞結尾（如「發瘋啦」）自動補上去語氣詞核心（如「發瘋」）。 */
    private static List<String> variantsFor(String term) {
        List<String> out = new ArrayList<>(normalizedList(VARIANTS.get(term)));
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
        return term != null && GENRE_TERMS.contains(term.toLowerCase(Locale.ROOT));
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
