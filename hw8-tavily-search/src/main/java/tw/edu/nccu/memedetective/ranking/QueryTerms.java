package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 查詢拆詞、多語系停用詞、格式詞判斷與自動關鍵字建立的共用工具。
 *
 * <p>集中於 {@code ranking} 套件以解除 {@code ranking <-> image} 雙向循環依賴，
 * 並讓 {@code /pages}、{@code /sites}、{@code /images} 共用一致的多語系切詞與降權規則。
 */
public final class QueryTerms {
    /** 格式／領域輔助詞（如「梗圖」「meme」「ミーム」「짤」「мем」）與主題詞同時出現時的基礎權重，避免壓過主題詞。 */
    public static final double GENRE_WEIGHT = 0.25;
    public static final int MAX_AUTO_TERM = 30;

    public static final Set<String> GENRE_TERMS = Set.of(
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

    private static final Pattern KATAKANA_RUN = Pattern.compile("[\\p{IsKatakana}ー]{2,}");

    private QueryTerms() {}

    public static boolean isGenreTerm(String term) {
        return term != null && GENRE_TERMS.contains(term.toLowerCase(Locale.ROOT));
    }

    private static boolean isStrippableEdge(int cp) {
        if (EmojiCatalog.isEmojiCodePoint(cp) || cp == 0xFE0F || cp == 0xFE0E || cp == 0x200D
                || (cp >= 0x1F3FB && cp <= 0x1F3FF)) {
            return false;
        }
        int type = Character.getType(cp);
        return type == Character.CONNECTOR_PUNCTUATION
                || type == Character.DASH_PUNCTUATION
                || type == Character.START_PUNCTUATION
                || type == Character.END_PUNCTUATION
                || type == Character.INITIAL_QUOTE_PUNCTUATION
                || type == Character.FINAL_QUOTE_PUNCTUATION
                || type == Character.OTHER_PUNCTUATION
                || type == Character.MATH_SYMBOL
                || type == Character.CURRENCY_SYMBOL
                || type == Character.MODIFIER_SYMBOL
                || type == Character.OTHER_SYMBOL;
    }

    /** 去除詞首尾標點（保留詞中冒號、連字號、撇號與 Emoji 繪文字，例如 Re:Zero、cat-like、don't、🐱）。 */
    public static String stripEdgePunctuation(String token) {
        if (token == null) return "";
        String s = token.strip();
        int start = 0;
        int end = s.length();
        while (start < end) {
            int cp = s.codePointAt(start);
            if (!isStrippableEdge(cp)) break;
            start += Character.charCount(cp);
        }
        while (end > start) {
            int cp = s.codePointBefore(end);
            if (!isStrippableEdge(cp)) break;
            end -= Character.charCount(cp);
        }
        String cleaned = s.substring(start, end);
        return cleaned.isEmpty() ? s : cleaned;
    }

    /** 針對無空格日文混合詞（如「猫ミーム面白い」），沿片假名區塊自然切分成子概念（「猫」「ミーム」「面白い」）。 */
    public static List<String> segmentMixedScript(String token) {
        return segmentMixedScript(token, t -> false);
    }

    public static List<String> segmentMixedScript(String token, Predicate<String> skipSplit) {
        if (token == null || token.length() < 4 || (skipSplit != null && skipSplit.test(token))) {
            return token == null ? List.of() : List.of(token);
        }
        if (!SitePolicy.HAS_HAN.matcher(token).find()) return List.of(token);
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

    /** 從查詢字串抽出自動關鍵字詞彙（過濾停用詞、去除首尾標點、切分無空格日文混合詞與 Emoji 語意展開、限制長度與總數）。 */
    public static List<String> keywordsFromQuery(String query) {
        if (query == null || query.isBlank()) return List.of();
        boolean preferZh = SitePolicy.HAS_HAN.matcher(query).find() && !SitePolicy.HAS_KANA.matcher(query).find();
        List<String> all = new ArrayList<>();
        for (String raw : EmojiCatalog.tokenizePreservingEmoji(query)) {
            if (EmojiCatalog.hasEmoji(raw)) {
                all.addAll(EmojiCatalog.semanticKeywordsFor(raw, preferZh));
                continue;
            }
            String cleaned = stripEdgePunctuation(raw);
            if (cleaned.isEmpty()) continue;
            for (String part : segmentMixedScript(cleaned)) {
                if (!part.isBlank()) all.add(part);
            }
        }
        List<String> kept = all.stream().filter(s -> !STOPWORDS.contains(s.toLowerCase(Locale.ROOT))).toList();
        return (kept.isEmpty() ? all : kept).stream()
                .map(t -> t.codePointCount(0, t.length()) > MAX_AUTO_TERM
                        ? t.substring(0, t.offsetByCodePoints(0, MAX_AUTO_TERM)) : t)
                .distinct().limit(KeywordParser.MAX_KEYWORDS).toList();
    }

    /**
     * 從搜尋詞直接建立 Keyword 清單（不經過 KeywordParser 的冒號權重語法，避免 Re:Zero 或 10:30 報錯或竄改權重）。
     * 梗圖優先模式下若含主題詞，格式詞（meme／梗圖／ミーム／짤／мем 等）權重降為 {@link #GENRE_WEIGHT}（0.25）。
     */
    public static List<Keyword> autoKeywordsFromQuery(String query, boolean memeFirst) {
        List<String> terms = keywordsFromQuery(query);
        boolean hasTopic = terms.stream().anyMatch(t -> !isGenreTerm(t));
        Map<String, Keyword> dedup = new LinkedHashMap<>();
        for (String t : terms) {
            double w = (memeFirst && hasTopic && isGenreTerm(t)) ? GENRE_WEIGHT : 1.0;
            dedup.putIfAbsent(KeywordCounter.normalize(t), new Keyword(t, w));
        }
        return new ArrayList<>(dedup.values());
    }

    public static String formatWeight(double w) {
        return w == Math.rint(w) ? String.valueOf((long) w) : String.valueOf(w);
    }
}
