package tw.edu.nccu.memedetective.ranking;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 計算關鍵字在文字中的實際出現次數（Stage 0）。
 *
 * <p>規則：
 * <ul>
 *   <li>文字與關鍵字都先做 Unicode NFKC 正規化、轉小寫，並把連續空白合併成一個空白。</li>
 *   <li>純英數關鍵字（例如 cat）需符合字詞邊界：「cat」不會算到「category」或「cats」裡。</li>
 *   <li>含中文等其他字元的關鍵字（例如 蛤、白貓）使用不重疊的子字串計數。</li>
 * </ul>
 */
public final class KeywordCounter {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern ASCII_WORD = Pattern.compile("[a-z0-9][a-z0-9 '\\-]*");

    private KeywordCounter() {}

    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return WHITESPACE.matcher(n).replaceAll(" ").strip();
    }

    /** text 需已經過 {@link #normalize(String)}，方便多個關鍵字重複使用同一份文字。 */
    public static int countNormalized(String normalizedText, String term) {
        String t = normalize(term);
        if (t.isEmpty() || normalizedText.isEmpty()) return 0;
        if (ASCII_WORD.matcher(t).matches()) {
            Pattern p = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(t) + "(?![\\p{L}\\p{N}])");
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
