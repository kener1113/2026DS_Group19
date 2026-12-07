package tw.edu.nccu.memedetective.ranking;

import java.text.Normalizer;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 計算關鍵字在文字中的實際出現次數（Stage 0）。
 *
 * <p>規則：
 * <ul>
 *   <li>文字與關鍵字都先做 Unicode NFKC 正規化、去除阿拉伯文母音符號（harakat）、轉小寫，並把連續空白合併成一個空白。</li>
 *   <li>空格分詞文字（拉丁含變音、西里爾、希臘、阿拉伯、希伯來等，例如 cat、café、кот、قط）需符合 Unicode 字詞邊界，
 *       避免「cat」算到「category」或「кот」算到「которая」。</li>
 *   <li>無空格文字（漢字、假名、泰文等）使用不重疊的子字串計數；單字韓文（如 짤）另防範誤中三字以上詞幹（如 짤막한）。</li>
 * </ul>
 */
public final class KeywordCounter {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern ARABIC_DIACRITICS = Pattern.compile("[\\u064B-\\u065F\\u0670\\u0640]");
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    /** 空格分詞的字母語系（含英歐重音、西里爾、希臘、阿拉伯、希伯來與數字），需套用 Unicode 字詞邊界。 */
    private static final Pattern SPACE_DELIMITED_WORD = Pattern.compile(
            "[\\p{IsLatin}\\p{IsCyrillic}\\p{IsGreek}\\p{IsArabic}\\p{IsHebrew}0-9]"
                    + "[\\p{IsLatin}\\p{IsCyrillic}\\p{IsGreek}\\p{IsArabic}\\p{IsHebrew}\\p{Mn}0-9 '\\-]*");
    private static final int MAX_PATTERN_CACHE = 512;
    private static final ConcurrentHashMap<String, Pattern> PATTERN_CACHE = new ConcurrentHashMap<>();

    private KeywordCounter() {}

    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC);
        n = ARABIC_DIACRITICS.matcher(n).replaceAll("");
        n = n.toLowerCase(Locale.ROOT);
        return WHITESPACE.matcher(n).replaceAll(" ").strip();
    }

    /** 去除拉丁重音／變音符號（如 Pokémon → pokemon、drôle → drole、über → uber、straße → strasse），供彈性變體比對。 */
    public static String foldDiacritics(String s) {
        if (s == null || s.isEmpty()) return "";
        String norm = normalize(s).replace("ß", "ss");
        String decomposed = Normalizer.normalize(norm, Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("");
    }

    /** 將日文片假名轉為平假名（如 ネコ → ねこ），供日文平片假名互通比對。 */
    public static String kanaToHiragana(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u30A1' && c <= '\u30F6') sb.append((char) (c - 0x60));
            else sb.append(c);
        }
        return sb.toString();
    }

    private static Pattern cachedBoundaryPattern(String key, String regex) {
        Pattern p = PATTERN_CACHE.get(key);
        if (p != null) return p;
        if (PATTERN_CACHE.size() >= MAX_PATTERN_CACHE) PATTERN_CACHE.clear();
        Pattern compiled = Pattern.compile(regex);
        PATTERN_CACHE.put(key, compiled);
        return compiled;
    }

    /** text 需已經過 {@link #normalize(String)}，方便多個關鍵字重複使用同一份文字。 */
    public static int countNormalized(String normalizedText, String term) {
        String t = normalize(term);
        if (t.isEmpty() || normalizedText.isEmpty()) return 0;
        if (SPACE_DELIMITED_WORD.matcher(t).matches()) {
            Pattern p = cachedBoundaryPattern("B:" + t, "(?<![\\p{L}\\p{N}])" + Pattern.quote(t) + "(?![\\p{L}\\p{N}])");
            Matcher m = p.matcher(normalizedText);
            int count = 0;
            while (m.find()) count++;
            return count;
        }
        // 單音節韓文（如 짤、밈）：允許獨立出現或接 1 字助詞／常見雙字複合詞（如 짤방、짤이），但避免誤中三字以上詞幹（如 짤막한）
        if (t.length() == 1 && Character.UnicodeScript.of(t.charAt(0)) == Character.UnicodeScript.HANGUL) {
            Pattern p = cachedBoundaryPattern("K1:" + t, "(?<![\\p{IsHangul}])" + Pattern.quote(t) + "(?![\\p{IsHangul}]{2,})");
            Matcher m = p.matcher(normalizedText);
            int count = 0;
            while (m.find()) count++;
            return count;
        }
        int count = 0;
        int from = 0;
        while (true) {
            int idx = normalizedText.indexOf(t, from);
            if (idx < 0) return count;
            count++;
            from = idx + t.length();
        }
    }

    public static int count(String text, String term) {
        return countNormalized(normalize(text), term);
    }
}
