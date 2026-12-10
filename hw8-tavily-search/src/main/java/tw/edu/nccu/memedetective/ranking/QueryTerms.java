package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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

    /** 符號（Emoji / 顏文字）語意轉譯結果：保留轉譯字串與命中的符號類型，供頁面上準確呈現提示標籤。 */
    public record SymbolQuery(String searchQuery, boolean hasEmoji, boolean hasKaomoji) {
        public boolean translated(String original) {
            return original != null && !searchQuery.equals(original);
        }

        public String hintLabel() {
            if (hasEmoji && hasKaomoji) return "表情符號／顏文字語意轉譯";
            if (hasKaomoji) return "顏文字語意轉譯";
            return "表情符號語意轉譯";
        }
    }

    /**
     * 統一轉譯查詢中的顏文字（Kaomoji）與 Emoji 繪文字：先辨識完整顏文字（保護含 {@code ✿}/{@code ♥} 的顏文字），
     * 再解析剩餘文字中的 Emoji，並去重連續重複符號；完全不含符號時原樣回傳。
     */
    public static SymbolQuery translateSymbols(String query) {
        if (query == null || query.isBlank()) return new SymbolQuery(query == null ? "" : query, false, false);
        List<KaomojiCatalog.Segment> segments = KaomojiCatalog.segment(query);
        boolean hasKaomoji = segments.stream().anyMatch(KaomojiCatalog.Segment::kaomoji);
        boolean hasEmoji = segments.stream().filter(s -> !s.kaomoji()).anyMatch(s -> EmojiCatalog.hasEmoji(s.text()));
        if (!hasKaomoji && !hasEmoji) return new SymbolQuery(query, false, false);
        if (!hasKaomoji) return new SymbolQuery(EmojiCatalog.toSearchQuery(query), true, false);

        boolean preferZh = KaomojiCatalog.preferZhForSegments(segments);
        Set<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (KaomojiCatalog.Segment seg : segments) {
            if (seg.kaomoji()) {
                KaomojiCatalog.KaomojiEntry e = seg.entry();
                String mapped = (preferZh && !e.zh().isBlank()) ? e.zh() : e.en();
                if (mapped.isBlank()) mapped = e.en();
                for (String part : mapped.split("\\s+")) {
                    String norm = part.toLowerCase(Locale.ROOT);
                    if (!part.isBlank() && seen.add(norm)) out.add(part);
                }
            } else {
                for (String tok : EmojiCatalog.tokenizePreservingEmoji(seg.text())) {
                    if (EmojiCatalog.hasEmoji(tok)) {
                        for (String part : EmojiCatalog.semanticKeywordsFor(tok, preferZh)) {
                            String norm = part.toLowerCase(Locale.ROOT);
                            if (!part.isBlank() && seen.add(norm)) out.add(part);
                        }
                    } else {
                        String norm = tok.toLowerCase(Locale.ROOT);
                        if (!tok.isBlank() && seen.add(norm)) out.add(tok);
                    }
                }
            }
        }
        String joined = String.join(" ", out).strip();
        if (joined.isEmpty()) return new SymbolQuery(query, hasEmoji, hasKaomoji);
        if (joined.codePointCount(0, joined.length()) > 300) {
            joined = joined.substring(0, joined.offsetByCodePoints(0, 300));
        }
        return new SymbolQuery(joined, hasEmoji, hasKaomoji);
    }

    public static String toSearchQuery(String query) {
        return translateSymbols(query).searchQuery();
    }

    /** 從查詢字串抽出自動關鍵字詞彙（過濾停用詞、去除首尾標點、切分無空格日文混合詞與顏文字／Emoji 語意展開、限制長度與總數）。 */
    public static List<String> keywordsFromQuery(String query) {
        if (query == null || query.isBlank()) return List.of();
        List<KaomojiCatalog.Segment> segments = KaomojiCatalog.segment(query);
        boolean preferZh = KaomojiCatalog.preferZhForSegments(segments);
        List<String> all = new ArrayList<>();
        for (KaomojiCatalog.Segment seg : segments) {
            if (seg.kaomoji()) {
                all.addAll(KaomojiCatalog.semanticKeywordsFor(seg.text(), preferZh));
                continue;
            }
            for (String raw : EmojiCatalog.tokenizePreservingEmoji(seg.text())) {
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
