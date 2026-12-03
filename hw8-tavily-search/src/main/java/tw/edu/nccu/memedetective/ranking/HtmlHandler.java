package tw.edu.nccu.memedetective.ranking;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/**
 * 抓取真實網頁並取出可見文字（Proposal 的 HtmlHandler）。
 *
 * <p>安全與禮貌限制：只接受 http/https、拒絕本機與內網位址（每次重新導向都重新檢查）、
 * 最多 3 次重新導向、單頁最多 2 MB、逾時 15 秒。所有失敗都回傳 {@link FetchStatus}，不丟例外，
 * 也不會捏造內容。
 */
@Component
public class HtmlHandler {
    public static final int MAX_BYTES = 2 * 1024 * 1024;
    public static final int MAX_REDIRECTS = 3;
    static final String USER_AGENT = "Mozilla/5.0 (compatible; MemeDetective-NCCU-DS-CourseProject/0.1)";

    private final HttpClient client;
    private final Predicate<URI> hostAllowed;

    public HtmlHandler() {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), HtmlHandler::isPublicHost);
    }

    HtmlHandler(HttpClient client, Predicate<URI> hostAllowed) {
        this.client = client;
        this.hostAllowed = hostAllowed;
    }

    private final ThreadLocal<String> lastHtml = new ThreadLocal<>();

    /** 抓取並同時回傳原始 HTML（評估實驗存檔用）；失敗時 html 為 null。 */
    public record PageWithHtml(FetchedPage page, String html) {}

    public PageWithHtml fetchWithHtml(String url) {
        lastHtml.remove();
        FetchedPage page = fetch(url);
        String html = page.ok() ? lastHtml.get() : null;
        lastHtml.remove();
        return new PageWithHtml(page, html);
    }

    /** 由已取得的 HTML 建立抓取結果（即時抓取與存檔重播共用）。 */
    public static FetchedPage fromHtml(String requestedUrl, String finalUrl, int httpStatus, String html) {
        Document doc = Jsoup.parse(html, finalUrl);
        List<String> links = extractLinks(doc);
        List<ImageContext> images = extractImages(doc);
        return new FetchedPage(requestedUrl, finalUrl, FetchStatus.OK, httpStatus, doc.title(), visibleText(doc), "", links, images);
    }

    private tw.edu.nccu.memedetective.DemoCache demo = tw.edu.nccu.memedetective.DemoCache.off();
    private final tools.jackson.databind.ObjectMapper mapper = new tools.jackson.databind.ObjectMapper();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setDemoCache(tw.edu.nccu.memedetective.DemoCache demo) { this.demo = demo; }

    /** 抓取網頁；Demo 存檔模式下改為錄製或重播（見 {@link tw.edu.nccu.memedetective.DemoCache}）。 */
    public FetchedPage fetch(String url) {
        if (demo.replay()) {
            var cached = demo.get("page", url);
            if (cached.isEmpty()) return FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, "Demo 重播模式：沒有這個網頁的存檔");
            var n = mapper.readTree(cached.get());
            FetchStatus status = FetchStatus.valueOf(n.path("status").asText());
            if (status == FetchStatus.OK) {
                String html = n.path("html").asText();
                lastHtml.set(html);
                return fromHtml(url, n.path("finalUrl").asText(url), n.path("httpStatus").asInt(200), html);
            }
            return FetchedPage.failure(url, status, n.path("httpStatus").asInt(0), n.path("message").asText(""));
        }
        FetchedPage page = fetchLive(url);
        if (demo.record()) {
            var n = mapper.createObjectNode();
            n.put("status", page.status().name());
            n.put("httpStatus", page.httpStatus());
            n.put("finalUrl", page.finalUrl());
            n.put("message", page.message());
            if (page.ok() && lastHtml.get() != null) n.put("html", lastHtml.get());
            demo.put("page", url, n.toString());
        }
        return page;
    }

    private FetchedPage fetchLive(String url) {
        URI uri;
        try {
            uri = URI.create(url.strip());
        } catch (IllegalArgumentException e) {
            return FetchedPage.failure(url, FetchStatus.INVALID_URL, 0, "無法解析網址");
        }
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!isHttpUrl(uri)) return FetchedPage.failure(url, FetchStatus.INVALID_URL, 0, "只接受 http/https 網址");
            if (!hostAllowed.test(uri)) return FetchedPage.failure(url, FetchStatus.BLOCKED_HOST, 0, "主機為本機或內網位址");
            HttpResponse<InputStream> response;
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(15))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml")
                        .GET().build();
                response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (HttpTimeoutException e) {
                return FetchedPage.failure(url, FetchStatus.TIMEOUT, 0, "連線逾時");
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, "抓取被中斷");
            } catch (IOException | IllegalArgumentException e) {
                return FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, e.getClass().getSimpleName());
            }
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                closeQuietly(response.body());
                String location = response.headers().firstValue("Location").orElse(null);
                if (location == null) return FetchedPage.failure(url, FetchStatus.HTTP_ERROR, status, "重新導向缺少 Location");
                try {
                    uri = uri.resolve(location);
                } catch (IllegalArgumentException e) {
                    return FetchedPage.failure(url, FetchStatus.INVALID_URL, status, "重新導向網址不合法");
                }
                continue;
            }
            if (status != 200) {
                closeQuietly(response.body());
                return FetchedPage.failure(url, FetchStatus.HTTP_ERROR, status, "HTTP " + status);
            }
            String contentType = response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
            if (!contentType.isEmpty() && !contentType.contains("html")) {
                closeQuietly(response.body());
                return FetchedPage.failure(url, FetchStatus.NOT_HTML, status, contentType);
            }
            byte[] bytes;
            try (InputStream in = response.body()) {
                bytes = readLimited(in);
            } catch (IOException e) {
                return FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, status, "讀取內容失敗");
            }
            if (bytes == null) return FetchedPage.failure(url, FetchStatus.TOO_LARGE, status, "超過 " + MAX_BYTES / 1024 / 1024 + " MB");
            String html = new String(bytes, charsetOf(contentType));
            lastHtml.set(html);
            return fromHtml(url, uri.toString(), status, html);
        }
        return FetchedPage.failure(url, FetchStatus.TOO_MANY_REDIRECTS, 0, "超過 " + MAX_REDIRECTS + " 次重新導向");
    }

    /** 取出每個 img 的文字證據；同一張圖出現多次時保留第一次。 */
    public static List<ImageContext> extractImages(Document doc) {
        List<ImageContext> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Element img : doc.select("img")) {
            String src = img.attr("abs:src");
            if (src.isEmpty() || src.startsWith("data:")) src = img.attr("abs:data-src");
            if (src.isEmpty() && !img.attr("srcset").isEmpty()) {
                String first = img.attr("srcset").strip().split("[\\s,]+")[0];
                src = first.isEmpty() ? "" : org.jsoup.internal.StringUtil.resolve(doc.location(), first);
            }
            if (src.isEmpty() || !seen.add(src)) continue;
            Element figure = img.closest("figure");
            String caption = figure == null ? "" : figure.select("figcaption").text();
            Element parent = img.parent();
            String nearby = parent == null ? "" : parent.text();
            if (!caption.isEmpty()) nearby = nearby.replace(caption, " ").strip();
            if (nearby.length() > 200) nearby = nearby.substring(0, 200);
            out.add(new ImageContext(src, img.attr("alt").strip(), img.attr("title").strip(), caption, nearby,
                    parseInt(img.attr("width")), parseInt(img.attr("height"))));
        }
        return out;
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.replaceAll("[^0-9]", "").isEmpty() ? "0" : s.replaceAll("[^0-9].*$", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 取出頁面中的 http/https 超連結（絕對網址、去掉 #fragment、保留出現順序、不重複）。 */
    public static List<String> extractLinks(Document doc) {
        Set<String> out = new LinkedHashSet<>();
        for (Element a : doc.select("a[href]")) {
            String abs = a.attr("abs:href");
            if (abs.isEmpty()) continue;
            int hash = abs.indexOf('#');
            if (hash >= 0) abs = abs.substring(0, hash);
            try {
                if (isHttpUrl(URI.create(abs))) out.add(abs);
            } catch (IllegalArgumentException ignored) {
                // 不合法的 href 直接略過
            }
        }
        return new ArrayList<>(out);
    }

    /**
     * 讀取網站的 robots.txt。回傳 null 代表沒有可用的 robots.txt（404、非 200 或抓取失敗），
     * 呼叫端依 {@link RobotsRules#allowAll()} 處理並記錄原因。
     */
    public String fetchRobotsTxt(URI siteRoot) {
        String key = siteRoot.resolve("/robots.txt").toString();
        if (demo.replay()) return demo.get("robots", key).filter(s -> !s.isEmpty()).orElse(null);
        String txt = fetchRobotsLive(siteRoot);
        if (demo.record()) demo.put("robots", key, txt == null ? "" : txt);
        return txt;
    }

    private String fetchRobotsLive(URI siteRoot) {
        URI robots = siteRoot.resolve("/robots.txt");
        if (!isHttpUrl(robots) || !hostAllowed.test(robots)) return null;
        try {
            HttpRequest request = HttpRequest.newBuilder(robots)
                    .timeout(Duration.ofSeconds(10))
                    .header("User-Agent", USER_AGENT)
                    .GET().build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = response.body()) {
                if (response.statusCode() != 200) return null;
                byte[] bytes = readLimited(in);
                return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | IllegalArgumentException e) {
            return null;
        }
    }

    /** 移除 script、style 等不可見元素，回傳「標題 + 內文」的可見文字。 */
    public static String visibleText(Document doc) {
        doc.select("script, style, noscript, template, svg, iframe").remove();
        String title = doc.title();
        String body = doc.body() == null ? "" : doc.body().text();
        return title.isEmpty() ? body : title + " " + body;
    }

    public static String visibleText(String html) {
        return visibleText(Jsoup.parse(html));
    }

    static boolean isHttpUrl(URI uri) {
        String scheme = uri.getScheme();
        return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                && uri.getHost() != null && uri.getUserInfo() == null;
    }

    static boolean isPublicHost(URI uri) {
        try {
            for (InetAddress a : InetAddress.getAllByName(uri.getHost())) {
                if (a.isLoopbackAddress() || a.isAnyLocalAddress() || a.isLinkLocalAddress()
                        || a.isSiteLocalAddress() || a.isMulticastAddress()) return false;
                byte[] b = a.getAddress();
                if (b.length == 16 && (b[0] & 0xfe) == 0xfc) return false; // IPv6 ULA fc00::/7
                if (b.length == 4 && (b[0] & 0xff) == 100 && (b[1] & 0xc0) == 64) return false; // CGNAT
            }
            return true;
        } catch (UnknownHostException e) {
            return true; // 交給實際連線回報 NETWORK_ERROR，而非誤標為內網
        }
    }

    private static byte[] readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int total = 0;
        int n;
        while ((n = in.read(buf)) != -1) {
            total += n;
            if (total > MAX_BYTES) return null;
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static Charset charsetOf(String contentType) {
        int idx = contentType.indexOf("charset=");
        if (idx >= 0) {
            String name = contentType.substring(idx + 8).replace("\"", "").split("[;\\s]")[0];
            try {
                return Charset.forName(name);
            } catch (Exception ignored) {
                // 未知編碼時退回 UTF-8
            }
        }
        return StandardCharsets.UTF_8;
    }

    private static void closeQuietly(InputStream in) {
        try {
            if (in != null) in.close();
        } catch (IOException ignored) {
            // ignore
        }
    }
}
