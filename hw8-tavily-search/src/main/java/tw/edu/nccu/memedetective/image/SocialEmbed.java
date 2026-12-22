package tw.edu.nccu.memedetective.image;

import java.math.BigInteger;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 將 Instagram、Threads 與 Facebook 的貼文網址或 Meta 爬蟲圖片網址（如 {@code lookaside.instagram.com}、
 * {@code lookaside.fbsbx.com/lookaside/crawler/threads/...}、
 * {@code lookaside.fbsbx.com/lookaside/crawler/media/?media_id=...}）解析為 Meta 官方公開的內嵌預覽網址。
 * <p>
 * Meta 對一般瀏覽器的第三方 {@code <img>} 直連與爬蟲網址會回傳 403、過期簽章或 {@code CORP: same-origin}，
 * 但官方內嵌端點（IG／Threads 的 {@code /embed/}、Facebook 的 {@code /plugins/post.php} 與
 * {@code /plugins/video.php}）允許以標準 {@code <iframe>} 公開顯示原貼文照片與影片，且不需任何 API Key，
 * 可在不調降名次的前提下讓 Meta 社群熱門梗圖正常呈現。
 */
public record SocialEmbed(String platform, String shortcode, String postUrl, String embedUrl) {

    private static final String IG_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    private static final BigInteger BASE_64 = BigInteger.valueOf(64);
    private static final int FB_EMBED_WIDTH = 350;

    private static final Pattern IG_POST_URL = Pattern.compile(
            "(?i)^https?://(?:www\\.|m\\.)?instagram\\.com/(?:[^/?#]+/)?(p|reel|reels|tv)/([A-Za-z0-9_-]{5,30})(?:[/?#]|$)");
    private static final Pattern IG_LOOKASIDE_MEDIA_ID = Pattern.compile(
            "(?i)(?:^|[?&])media_id=(\\d{6,25})(?:[_&#]|$)");
    private static final Pattern THREADS_POST_URL = Pattern.compile(
            "(?i)^https?://(?:www\\.)?threads\\.(?:net|com)/(?:@([A-Za-z0-9._]+)/post|t)/([A-Za-z0-9_-]{5,30})(?:[/?#]|$)");
    private static final Pattern THREADS_LOOKASIDE_URL = Pattern.compile(
            "(?i)^https?://lookaside\\.fbsbx\\.com/lookaside/crawler/threads/([A-Za-z0-9_-]{5,30})(?:[/?#]|$)");
    private static final Pattern FB_LOOKASIDE_MEDIA_URL = Pattern.compile(
            "(?i)^https?://lookaside\\.fbsbx\\.com/lookaside/crawler/media/?\\?(?:[^#]*&)?media_id=(\\d{5,25})(?:[&#]|$)");
    private static final Pattern FB_POST_PATH = Pattern.compile(
            "(?i)^/(?:groups/[^/?#]+/(?:posts|permalink)/((?=[A-Za-z0-9._-]{5,120}$)(?=.*\\d)[A-Za-z0-9._-]+)|[^/?#]+/(?:posts|photos)/(?:[^/?#]+/)*((?=[A-Za-z0-9._-]{5,120}$)(?=.*\\d)[A-Za-z0-9._-]+)|share/p/([A-Za-z0-9_-]{5,40}))$");
    private static final Pattern FB_VIDEO_PATH = Pattern.compile(
            "(?i)^/(?:[^/?#]+/videos/(?:[^/?#]+/)*(\\d{5,25})|reels?/(\\d{5,25})|share/[rv]/([A-Za-z0-9_-]{5,40}))$");
    private static final Pattern FB_NUMERIC_ID = Pattern.compile("^\\d{5,25}$");
    private static final Pattern FB_STORY_ID = Pattern.compile("^[A-Za-z0-9_-]{5,120}$");
    private static final Pattern FB_SAFE_SET = Pattern.compile("^[A-Za-z0-9._-]{2,80}$");

    /**
     * 依圖片網址與來源頁網址解析官方 IG／Threads／Facebook 內嵌資訊；若非 Meta 貼文圖片則回傳 {@code null}。
     */
    public static SocialEmbed resolve(String imageUrl, String sourcePageUrl) {
        String img = imageUrl == null ? "" : imageUrl.strip();
        String src = sourcePageUrl == null ? "" : sourcePageUrl.strip();

        // 1. 優先解析明確的來源頁（支援 Instagram、Threads 與 Facebook 公開貼文／照片／影片）
        SocialEmbed fromSrc = resolvePostUrl(src);
        if (fromSrc != null && (isMetaImageHost(img) || isMetaImageHost(src))) {
            return fromSrc;
        }

        // 2. 圖片網址本身是 Instagram / Threads / Facebook 貼文網址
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

        // 4. Facebook 爬蟲縮圖網址：https://lookaside.fbsbx.com/lookaside/crawler/media/?media_id=<FBID>
        Matcher fm = FB_LOOKASIDE_MEDIA_URL.matcher(img);
        if (fm.find()) {
            String fbid = fm.group(1);
            String postUrl = "https://www.facebook.com/photo/?fbid=" + fbid;
            return new SocialEmbed("Facebook", fbid, postUrl, facebookEmbedUrl(postUrl, false));
        }

        // 5. Instagram 爬蟲縮圖網址：https://lookaside.instagram.com/seo/google_widget/crawler/?media_id=<BIGINT>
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
        return resolveFacebookPostUrl(url);
    }

    private static SocialEmbed resolveFacebookPostUrl(String url) {
        URI uri;
        try {
            uri = URI.create(url.strip());
        } catch (IllegalArgumentException e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("https") || scheme.equalsIgnoreCase("http"))) {
            return null;
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        if (!isFacebookWebHost(host)) return null;

        String rawPath = uri.getRawPath() == null ? "" : uri.getRawPath();
        String pathLower = rawPath.toLowerCase(Locale.ROOT);
        String rawQuery = uri.getRawQuery() == null ? "" : uri.getRawQuery();

        // /photo/?fbid=... 或 /photo.php?fbid=...
        if (pathLower.equals("/photo") || pathLower.equals("/photo/") || pathLower.equals("/photo.php")) {
            String fbid = queryParam(rawQuery, "fbid");
            if (fbid != null && FB_NUMERIC_ID.matcher(fbid).matches()) {
                String set = queryParam(rawQuery, "set");
                String postUrl = "https://www.facebook.com/photo/?fbid=" + fbid
                        + (set != null && FB_SAFE_SET.matcher(set).matches() ? "&set=" + set : "");
                return new SocialEmbed("Facebook", fbid, postUrl, facebookEmbedUrl(postUrl, false));
            }
            return null;
        }

        // /permalink.php?story_fbid=...&id=... 或 /story.php?story_fbid=...&id=...
        if (pathLower.equals("/permalink.php") || pathLower.equals("/story.php")) {
            String storyFbid = queryParam(rawQuery, "story_fbid");
            String id = queryParam(rawQuery, "id");
            if (storyFbid != null && FB_STORY_ID.matcher(storyFbid).matches()
                    && id != null && FB_NUMERIC_ID.matcher(id).matches()) {
                String postUrl = "https://www.facebook.com/permalink.php?story_fbid=" + storyFbid + "&id=" + id;
                return new SocialEmbed("Facebook", storyFbid, postUrl, facebookEmbedUrl(postUrl, false));
            }
            return null;
        }

        // /watch/?v=<VIDEO_ID>
        if (pathLower.equals("/watch") || pathLower.equals("/watch/")) {
            String vid = queryParam(rawQuery, "v");
            if (vid != null && FB_NUMERIC_ID.matcher(vid).matches()) {
                String postUrl = "https://www.facebook.com/watch/?v=" + vid;
                return new SocialEmbed("Facebook", vid, postUrl, facebookEmbedUrl(postUrl, true));
            }
            return null;
        }

        String cleanPath = stripTrailingSlash(rawPath);

        // /<page>/videos/.../<id>、/reel/<id>、/share/r/<id>、/share/v/<id>
        Matcher vidMatcher = FB_VIDEO_PATH.matcher(cleanPath);
        if (vidMatcher.matches()) {
            String id = firstNonBlank(vidMatcher.group(1), vidMatcher.group(2), vidMatcher.group(3));
            String postUrl = "https://www.facebook.com" + cleanPath;
            return new SocialEmbed("Facebook", id, postUrl, facebookEmbedUrl(postUrl, true));
        }

        // /<page>/posts/...、/<page>/photos/...、/groups/<g>/posts/...、/share/p/...
        Matcher postMatcher = FB_POST_PATH.matcher(cleanPath);
        if (postMatcher.matches()) {
            String id = firstNonBlank(postMatcher.group(1), postMatcher.group(2), postMatcher.group(3));
            String postUrl = "https://www.facebook.com" + cleanPath;
            return new SocialEmbed("Facebook", id, postUrl, facebookEmbedUrl(postUrl, false));
        }

        return null;
    }

    private static String facebookEmbedUrl(String postUrl, boolean video) {
        String endpoint = video ? "https://www.facebook.com/plugins/video.php" : "https://www.facebook.com/plugins/post.php";
        return endpoint + "?href=" + URLEncoder.encode(postUrl, StandardCharsets.UTF_8)
                + "&show_text=false&width=" + FB_EMBED_WIDTH;
    }

    private static boolean isFacebookWebHost(String host) {
        return host.equals("facebook.com") || host.equals("www.facebook.com")
                || host.equals("m.facebook.com") || host.equals("mbasic.facebook.com")
                || host.equals("web.facebook.com") || host.equals("touch.facebook.com")
                || host.equals("fb.com") || host.equals("www.fb.com") || host.equals("m.fb.com");
    }

    private static String queryParam(String rawQuery, String name) {
        if (rawQuery == null || rawQuery.isEmpty()) return null;
        for (String pair : rawQuery.split("&")) {
            int eq = pair.indexOf('=');
            if (eq > 0 && pair.substring(0, eq).equalsIgnoreCase(name)) {
                return pair.substring(eq + 1);
            }
        }
        return null;
    }

    private static String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v;
        }
        return "";
    }

    private static String stripTrailingSlash(String path) {
        return (path.length() > 1 && path.endsWith("/")) ? path.substring(0, path.length() - 1) : path;
    }

    static boolean isMetaImageHost(String url) {
        String host = hostOf(url);
        if (host == null) return false;
        return host.equals("instagram.com") || host.endsWith(".instagram.com")
                || host.equals("cdninstagram.com") || host.endsWith(".cdninstagram.com")
                || host.equals("threads.net") || host.endsWith(".threads.net")
                || host.equals("threads.com") || host.endsWith(".threads.com")
                || host.equals("facebook.com") || host.endsWith(".facebook.com")
                || host.equals("fb.com") || host.endsWith(".fb.com")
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
