package tw.edu.nccu.memedetective.image;

import java.math.BigInteger;
import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 將 Instagram 與 Threads 的貼文網址或 Meta 爬蟲圖片網址（如 {@code lookaside.instagram.com}、
 * {@code lookaside.fbsbx.com/lookaside/crawler/threads/...}）解析為 Meta 官方公開的內嵌預覽網址。
 * <p>
 * Meta 對一般瀏覽器的第三方 {@code <img>} 直連與爬蟲網址會回傳 403 或 {@code CORP: same-origin}，
 * 但官方 {@code /embed/} 端點允許以標準 {@code <iframe>} 公開顯示原貼文照片，且不需任何 API Key，
 * 可在不調降名次的前提下讓 IG／Threads 熱門梗圖正常呈現。
 */
public record SocialEmbed(String platform, String shortcode, String postUrl, String embedUrl) {

    private static final String IG_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    private static final BigInteger BASE_64 = BigInteger.valueOf(64);

    private static final Pattern IG_POST_URL = Pattern.compile(
            "(?i)^https?://(?:www\\.|m\\.)?instagram\\.com/(?:[^/?#]+/)?(p|reel|reels|tv)/([A-Za-z0-9_-]{5,30})(?:[/?#]|$)");
    private static final Pattern IG_LOOKASIDE_MEDIA_ID = Pattern.compile(
            "(?i)(?:^|[?&])media_id=(\\d{6,25})(?:[_&#]|$)");
    private static final Pattern THREADS_POST_URL = Pattern.compile(
            "(?i)^https?://(?:www\\.)?threads\\.(?:net|com)/(?:@([A-Za-z0-9._]+)/post|t)/([A-Za-z0-9_-]{5,30})(?:[/?#]|$)");
    private static final Pattern THREADS_LOOKASIDE_URL = Pattern.compile(
            "(?i)^https?://lookaside\\.fbsbx\\.com/lookaside/crawler/threads/([A-Za-z0-9_-]{5,30})(?:[/?#]|$)");

    /**
     * 依圖片網址與來源頁網址解析官方 IG／Threads 內嵌資訊；若非 Meta 貼文圖片則回傳 {@code null}。
     */
    public static SocialEmbed resolve(String imageUrl, String sourcePageUrl) {
        String img = imageUrl == null ? "" : imageUrl.strip();
        String src = sourcePageUrl == null ? "" : sourcePageUrl.strip();

        // 1. 優先解析明確的來源頁（支援 Instagram 貼文／Reels 與 Threads 貼文）
        SocialEmbed fromSrc = resolvePostUrl(src);
        if (fromSrc != null && (isMetaImageHost(img) || isMetaImageHost(src))) {
            return fromSrc;
        }

        // 2. 圖片網址本身是 Instagram / Threads 貼文網址
        SocialEmbed fromImgPost = resolvePostUrl(img);
        if (fromImgPost != null) {
            return fromImgPost;
        }

        // 3. Threads 爬蟲縮圖網址：https://lookaside.fbsbx.com/lookaside/crawler/threads/<SHORTCODE>/...
        Matcher tm = THREADS_LOOKASIDE_URL.matcher(img);
        if (tm.find()) {
            String code = tm.group(1);
            return new SocialEmbed(
                    "Threads",
                    code,
                    "https://www.threads.com/t/" + code,
                    "https://www.threads.com/t/" + code + "/embed");
        }

        // 4. Instagram 爬蟲縮圖網址：https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=<BIGINT>
        String igCode = extractInstagramShortcodeFromMediaId(img);
        if (igCode != null) {
            return new SocialEmbed(
                    "Instagram",
                    igCode,
                    "https://www.instagram.com/p/" + igCode + "/",
                    "https://www.instagram.com/p/" + igCode + "/embed/");
        }

        return null;
    }

    /** 若網址屬於 lookaside.instagram.com 並帶有效 media_id，換算為 Instagram 貼文 shortcode；否則回傳 null。 */
    public static String extractInstagramShortcodeFromMediaId(String url) {
        if (url == null || url.isBlank()) return null;
        String host = hostOf(url);
        if (host == null || !(host.equals("lookaside.instagram.com") || host.endsWith(".instagram.com"))) {
            return null;
        }
        Matcher m = IG_LOOKASIDE_MEDIA_ID.matcher(url);
        if (!m.find()) return null;
        return mediaIdToShortcode(m.group(1));
    }

    /** 依 Instagram 公開規則將 64-bit 數值 media_id 轉為 Base64URL shortcode。 */
    public static String mediaIdToShortcode(String numericMediaId) {
        if (numericMediaId == null || !numericMediaId.matches("\\d{6,25}")) return null;
        BigInteger n = new BigInteger(numericMediaId);
        if (n.signum() <= 0) return null;
        StringBuilder sb = new StringBuilder(16);
        while (n.signum() > 0) {
            BigInteger[] qr = n.divideAndRemainder(BASE_64);
            sb.append(IG_ALPHABET.charAt(qr[1].intValue()));
            n = qr[0];
        }
        return sb.reverse().toString();
    }

    private static SocialEmbed resolvePostUrl(String url) {
        if (url == null || url.isBlank()) return null;
        Matcher ig = IG_POST_URL.matcher(url);
        if (ig.find()) {
            String rawKind = ig.group(1).toLowerCase(Locale.ROOT);
            String kind = (rawKind.equals("reel") || rawKind.equals("reels")) ? "reel" : "p";
            String code = ig.group(2);
            return new SocialEmbed(
                    "Instagram",
                    code,
                    "https://www.instagram.com/" + kind + "/" + code + "/",
                    "https://www.instagram.com/" + kind + "/" + code + "/embed/");
        }
        Matcher th = THREADS_POST_URL.matcher(url);
        if (th.find()) {
            String user = th.group(1);
            String code = th.group(2);
            String base = (user != null && !user.isBlank())
                    ? "https://www.threads.com/@" + user + "/post/" + code
                    : "https://www.threads.com/t/" + code;
            return new SocialEmbed("Threads", code, base, base + "/embed");
        }
        return null;
    }

    static boolean isMetaImageHost(String url) {
        String host = hostOf(url);
        if (host == null) return false;
        return host.equals("instagram.com") || host.endsWith(".instagram.com")
                || host.equals("cdninstagram.com") || host.endsWith(".cdninstagram.com")
                || host.equals("threads.net") || host.endsWith(".threads.net")
                || host.equals("threads.com") || host.endsWith(".threads.com")
                || host.equals("fbsbx.com") || host.endsWith(".fbsbx.com")
                || host.equals("fbcdn.net") || host.endsWith(".fbcdn.net");
    }

    private static String hostOf(String url) {
        if (url == null || url.isBlank()) return null;
        try {
            String host = URI.create(url.strip()).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
