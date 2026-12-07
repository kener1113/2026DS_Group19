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
    private final RecentPageCache recentCache;
    private final RobotsCache robotsCache;
    private final java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.CompletableFuture<PageWithHtml>> inFlight =
            new java.util.concurrent.ConcurrentHashMap<>();

    public HtmlHandler() {
        this(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build(), HtmlHandler::isPublicHost, new RecentPageCache(100, 5 * 60 * 1000L, System::currentTimeMillis));
    }

    HtmlHandler(HttpClient client, Predicate<URI> hostAllowed) {
        this(client, hostAllowed, null);
    }

    HtmlHandler(HttpClient client, Predicate<URI> hostAllowed, RecentPageCache recentCache) {
        this.client = client;
        this.hostAllowed = hostAllowed;
        this.recentCache = recentCache;
        this.robotsCache = recentCache != null ? new RobotsCache(100, 15 * 60 * 1000L, System::currentTimeMillis) : null;
    }

    /** 短期 robots.txt 快取（15 分鐘，以 host 為鍵），避免 /sites 連續查詢重複抓取同站 robots.txt。 */
    private static final class RobotsCache {
        private record CachedRobots(String txt, long at) {}
        private final int max;
        private final long ttlMillis;
        private final java.util.function.LongSupplier clock;
        private final java.util.LinkedHashMap<String, CachedRobots> map = new java.util.LinkedHashMap<>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, CachedRobots> e) { return size() > max; }
        };

        RobotsCache(int max, long ttlMillis, java.util.function.LongSupplier clock) {
            this.max = max;
            this.ttlMillis = ttlMillis;
            this.clock = clock;
        }

        synchronized CachedRobots get(String key) {
            CachedRobots e = map.get(key);
            if (e == null) return null;
            if (clock.getAsLong() - e.at() > ttlMillis) { map.remove(key); return null; }
            return e;
        }

        synchronized void put(String key, String txt) { map.put(key, new CachedRobots(txt, clock.getAsLong())); }
    }

    /** 抓取並同時回傳原始 HTML（評估實驗存檔與 Demo 錄製共用）；失敗時 html 為 null。 */
    public record PageWithHtml(FetchedPage page, String html) {}

    /** 最近抓取成功網頁的短期 LRU 快取（預設 100 頁、5 分鐘），調整 λ/μ 重排時不必重抓所有來源頁。 */
    static final class RecentPageCache {
        private record Cached(PageWithHtml value, long at) {}
        private final int max;
        private final long ttlMillis;
        private final java.util.function.LongSupplier clock;
        private final java.util.LinkedHashMap<String, Cached> map = new java.util.LinkedHashMap<>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Cached> e) { return size() > max; }
        };

        RecentPageCache(int max, long ttlMillis, java.util.function.LongSupplier clock) {
            this.max = max;
            this.ttlMillis = ttlMillis;
            this.clock = clock;
        }

        synchronized PageWithHtml get(String key) {
            Cached e = map.get(key);
            if (e == null) return null;
            if (clock.getAsLong() - e.at() > ttlMillis) { map.remove(key); return null; }
            return e.value();
        }

        synchronized void put(String key, PageWithHtml value) { map.put(key, new Cached(value, clock.getAsLong())); }
    }

    public PageWithHtml fetchWithHtml(String url) {
        if (demo.replay()) {
            var cached = demo.get("page", url);
            if (cached.isEmpty()) return new PageWithHtml(FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, "Demo 重播模式：沒有這個網頁的存檔"), null);
            var n = mapper.readTree(cached.get());
            FetchStatus status = FetchStatus.valueOf(n.path("status").asText());
            if (status == FetchStatus.OK) {
                String html = n.path("html").asText();
                return new PageWithHtml(fromHtml(url, n.path("finalUrl").asText(url), n.path("httpStatus").asInt(200), html), html);
            }
            return new PageWithHtml(FetchedPage.failure(url, status, n.path("httpStatus").asInt(0), n.path("message").asText("")), null);
        }
        String cacheKey = SiteExplorer.normalize(url == null ? "" : url.strip());
        if (recentCache != null && !demo.record()) {
            PageWithHtml hit = recentCache.get(cacheKey);
            if (hit != null) return hit;
        }
        java.util.concurrent.CompletableFuture<PageWithHtml> mine = new java.util.concurrent.CompletableFuture<>();
        java.util.concurrent.CompletableFuture<PageWithHtml> running = inFlight.putIfAbsent(cacheKey, mine);
        if (running != null) {
            try {
                return running.join();
            } catch (Exception ignored) {
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, "抓取發生錯誤"), null);
            }
        }
        PageWithHtml result;
        try {
            result = fetchLive(url);
            if (recentCache != null && result.page().ok()) recentCache.put(cacheKey, result);
            if (demo.record()) {
                FetchedPage page = result.page();
                var n = mapper.createObjectNode();
                n.put("status", page.status().name());
                n.put("httpStatus", page.httpStatus());
                n.put("finalUrl", page.finalUrl());
                n.put("message", page.message());
                if (page.ok() && result.html() != null) n.put("html", result.html());
                demo.put("page", url, n.toString());
            }
            mine.complete(result);
            return result;
        } catch (RuntimeException e) {
            mine.completeExceptionally(e);
            throw e;
        } finally {
            inFlight.remove(cacheKey, mine);
        }
    }

    /** 由已取得的 HTML 建立抓取結果（即時抓取與存檔重播共用）。 */
    public static FetchedPage fromHtml(String requestedUrl, String finalUrl, int httpStatus, String html) {
        return fromDocument(requestedUrl, finalUrl, httpStatus, Jsoup.parse(html, finalUrl));
    }

    private static FetchedPage fromDocument(String requestedUrl, String finalUrl, int httpStatus, Document doc) {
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
        return fetchWithHtml(url).page();
    }

    private PageWithHtml fetchLive(String url) {
        URI uri;
        try {
            uri = URI.create(url.strip());
        } catch (IllegalArgumentException e) {
            return new PageWithHtml(FetchedPage.failure(url, FetchStatus.INVALID_URL, 0, "無法解析網址"), null);
        }
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!isHttpUrl(uri)) return new PageWithHtml(FetchedPage.failure(url, FetchStatus.INVALID_URL, 0, "只接受 http/https 網址"), null);
            if (!hostAllowed.test(uri)) return new PageWithHtml(FetchedPage.failure(url, FetchStatus.BLOCKED_HOST, 0, "主機為本機或內網位址"), null);
            HttpResponse<InputStream> response;
            try {
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(6))
                        .header("User-Agent", USER_AGENT)
                        .header("Accept", "text/html,application/xhtml+xml")
                        .GET().build();
                response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            } catch (HttpTimeoutException e) {
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.TIMEOUT, 0, "連線逾時"), null);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, "抓取被中斷"), null);
            } catch (IOException | IllegalArgumentException e) {
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, e.getClass().getSimpleName()), null);
            }
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                closeQuietly(response.body());
                String location = response.headers().firstValue("Location").orElse(null);
                if (location == null) return new PageWithHtml(FetchedPage.failure(url, FetchStatus.HTTP_ERROR, status, "重新導向缺少 Location"), null);
                try {
                    uri = uri.resolve(location);
                } catch (IllegalArgumentException e) {
                    return new PageWithHtml(FetchedPage.failure(url, FetchStatus.INVALID_URL, status, "重新導向網址不合法"), null);
                }
                continue;
            }
            if (status != 200) {
                closeQuietly(response.body());
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.HTTP_ERROR, status, "HTTP " + status), null);
            }
            String contentType = response.headers().firstValue("Content-Type").orElse("").toLowerCase(Locale.ROOT);
            if (!contentType.isEmpty() && !contentType.contains("html")) {
                closeQuietly(response.body());
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.NOT_HTML, status, contentType), null);
            }
            byte[] bytes;
            try (InputStream in = response.body()) {
                bytes = readLimited(in);
            } catch (IOException e) {
                return new PageWithHtml(FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, status, "讀取內容失敗"), null);
            }
            if (bytes == null) return new PageWithHtml(FetchedPage.failure(url, FetchStatus.TOO_LARGE, status, "超過 " + MAX_BYTES / 1024 / 1024 + " MB"), null);
            String headerCharset = headerCharsetName(contentType);
            Document doc;
            try {
                // 由 Jsoup 自動偵測 HTTP header → BOM → HTML <meta charset>（修復 Shift_JIS / EUC-KR / Windows-1251 / Big5 亂碼）
                doc = Jsoup.parse(new java.io.ByteArrayInputStream(bytes), headerCharset, uri.toString());
            } catch (IOException e) {
                String fallback = new String(bytes, charsetOf(contentType));
                return new PageWithHtml(fromHtml(url, uri.toString(), status, fallback), fallback);
            }
            Charset detected = doc.charset() != null ? doc.charset() : charsetOf(contentType);
            String html = new String(bytes, detected);
            return new PageWithHtml(fromDocument(url, uri.toString(), status, doc), html);
        }
        return new PageWithHtml(FetchedPage.failure(url, FetchStatus.TOO_MANY_REDIRECTS, 0, "超過 " + MAX_REDIRECTS + " 次重新導向"), null);
    }

    /** 取出每個 img 的文字證據；同一張圖出現多次時保留第一次，並同時索引 srcset / data-src 等備用網址。 */
    public static List<ImageContext> extractImages(Document doc) {
        List<ImageContext> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (Element img : doc.select("img")) {
            String src = img.attr("abs:src");
            if (src.isEmpty() || src.startsWith("data:")) src = img.attr("abs:data-src");
            if (src.isEmpty() || src.startsWith("data:")) src = img.attr("abs:data-lazy-src");
            if (src.isEmpty() || src.startsWith("data:")) src = img.attr("abs:data-original");
            if (src.isEmpty() && !img.attr("srcset").isEmpty()) {
                String first = img.attr("srcset").strip().split("[\\s,]+")[0];
                src = first.isEmpty() ? "" : org.jsoup.internal.StringUtil.resolve(doc.location(), first);
            }
            if (src.isEmpty() || !seen.add(src)) continue;
            Set<String> extras = new LinkedHashSet<>();
            for (String attr : List.of("abs:data-src", "abs:data-lazy-src", "abs:data-original")) {
                String u = img.attr(attr);
                if (!u.isEmpty() && !u.startsWith("data:") && !u.equals(src)) extras.add(u);
            }
            for (String attr : List.of("srcset", "data-srcset")) {
                String ss = img.attr(attr);
                if (ss.isEmpty()) continue;
                for (String entry : ss.split(",")) {
                    String candidate = entry.strip().split("\\s+")[0];
                    if (candidate.isEmpty() || candidate.startsWith("data:")) continue;
                    String resolved = org.jsoup.internal.StringUtil.resolve(doc.location(), candidate);
                    if (!resolved.isEmpty() && !resolved.equals(src)) extras.add(resolved);
                }
            }
            Element figure = img.closest("figure");
            String caption = figure == null ? "" : figure.select("figcaption").text();
            Element parent = img.parent();
            String nearby = parent == null ? "" : parent.text();
            // 圖片常被純 <a> / <picture> / <span> 包住導致 parent.text() 為空，適度向上一層取卡片／標題文字（不動 <figure>）
            if (nearby.isEmpty() && figure == null && parent != null) {
                String tag = parent.tagName().toLowerCase(Locale.ROOT);
                if ("a".equals(tag) || "picture".equals(tag) || "span".equals(tag)) {
                    Element grand = parent.parent();
                    if (grand != null && !"body".equalsIgnoreCase(grand.tagName()) && !"html".equalsIgnoreCase(grand.tagName())) {
                        nearby = grand.text();
                    }
                }
            }
            if (!caption.isEmpty()) nearby = nearby.replace(caption, " ").strip();
            if (nearby.length() > 200) nearby = nearby.substring(0, 200);
            out.add(new ImageContext(src, img.attr("alt").strip(), img.attr("title").strip(), caption, nearby,
                    parseInt(img.attr("width")), parseInt(img.attr("height")), List.copyOf(extras)));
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

    /** 取出頁面中的 http/https 超連結（絕對網址、去掉 #fragment、優先正文連結再放 nav/header/footer、同區保留出現順序、不重複）。 */
    public static List<String> extractLinks(Document doc) {
        Set<String> content = new LinkedHashSet<>();
        Set<String> chrome = new LinkedHashSet<>();
        for (Element a : doc.select("a[href]")) {
            String abs = a.attr("abs:href");
            if (abs.isEmpty()) continue;
            int hash = abs.indexOf('#');
            if (hash >= 0) abs = abs.substring(0, hash);
            try {
                if (!isHttpUrl(URI.create(abs))) continue;
                boolean inChrome = a.closest("nav, header, footer, aside") != null;
                if (inChrome) chrome.add(abs);
                else content.add(abs);
            } catch (IllegalArgumentException ignored) {
                // 不合法的 href 直接略過
            }
        }
        content.addAll(chrome);
        return new ArrayList<>(content);
    }

    /**
     * 讀取網站的 robots.txt。回傳 null 代表沒有可用的 robots.txt（404、非 200 或抓取失敗），
     * 呼叫端依 {@link RobotsRules#allowAll()} 處理並記錄原因。
     */
    public String fetchRobotsTxt(URI siteRoot) {
        String key = siteRoot.resolve("/robots.txt").toString();
        if (demo.replay()) return demo.get("robots", key).filter(s -> !s.isEmpty()).orElse(null);
        if (robotsCache != null && !demo.record()) {
            RobotsCache.CachedRobots hit = robotsCache.get(key);
            if (hit != null) return hit.txt();
        }
        String txt = fetchRobotsLive(siteRoot);
        if (robotsCache != null) robotsCache.put(key, txt);
        if (demo.record()) demo.put("robots", key, txt == null ? "" : txt);
        return txt;
    }

    private String fetchRobotsLive(URI siteRoot) {
        URI robots = siteRoot.resolve("/robots.txt");
        if (!isHttpUrl(robots) || !hostAllowed.test(robots)) return null;
        try {
            HttpRequest request = HttpRequest.newBuilder(robots)
                    .timeout(Duration.ofSeconds(4))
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

    private static String headerCharsetName(String contentType) {
        int idx = contentType.indexOf("charset=");
        if (idx >= 0) {
            String name = contentType.substring(idx + 8).replace("\"", "").split("[;\\s]")[0];
            try {
                if (!name.isEmpty()) return Charset.forName(name).name();
            } catch (Exception ignored) {
                // 未知編碼交由 Jsoup 自行偵測
            }
        }
        return null;
    }

    private static Charset charsetOf(String contentType) {
        String name = headerCharsetName(contentType);
        return name != null ? Charset.forName(name) : StandardCharsets.UTF_8;
    }

    private static void closeQuietly(InputStream in) {
        try {
            if (in != null) in.close();
        } catch (IOException ignored) {
            // ignore
        }
    }
}
