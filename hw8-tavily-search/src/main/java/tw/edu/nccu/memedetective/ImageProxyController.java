package tw.edu.nccu.memedetective;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tw.edu.nccu.memedetective.ranking.BackendExecutors;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;
import tw.edu.nccu.memedetective.ranking.TtlLruCache;

/**
 * 圖片載入備援代理（僅在前端 {@code <img>} 直連觸發 {@code onerror} 時呼叫）：
 * <ul>
 *   <li>解決「強制要求站內 Referer 防盜鏈」（如 Fandom、Pixiv、部分論壇／素材圖床）與
 *       「回傳 {@code Cross-Origin-Resource-Policy: same-origin}」導致瀏覽器直連破圖的問題。</li>
 *   <li>嚴格 SSRF 防護：僅允許公開 http/https 主機，每次重導向均重新檢查，最多 3 次重導向。</li>
 *   <li>僅回傳點陣圖片（排除 SVG 與 HTML，避免 XSS），大小上限 5 MB、逾時 5 秒、有界併發，不影響搜尋排序。</li>
 * </ul>
 */
@RestController
public class ImageProxyController {
    static final int MAX_BYTES = 5 * 1024 * 1024;
    static final int MAX_REDIRECTS = 3;
    static final long READ_TIMEOUT_MS = 5_000L;
    static final int MAX_CONCURRENT = 16;
    private static final long NEGATIVE_CACHE_TTL_MS = 2 * 60 * 1000L;
    private static final String BROWSER_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final String IMAGE_ACCEPT = "image/avif,image/webp,image/apng,image/*,*/*;q=0.8";

    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/jpg", "image/png", "image/gif", "image/webp",
            "image/avif", "image/bmp", "image/x-icon", "image/vnd.microsoft.icon");

    private final HttpClient client;
    private final Predicate<URI> hostAllowed;
    private final ScheduledExecutorService timeoutScheduler;
    private final Semaphore slots = new Semaphore(MAX_CONCURRENT, true);
    private final TtlLruCache<String, Integer> failedUrls =
            new TtlLruCache<>(256, NEGATIVE_CACHE_TTL_MS, System::currentTimeMillis);

    @Autowired
    public ImageProxyController(BackendExecutors executors) {
        this(HttpClient.newBuilder()
                        .connectTimeout(Duration.ofMillis(3500))
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build(),
                HtmlHandler::isPublicHost,
                executors.timeoutScheduler());
    }

    ImageProxyController(HttpClient client, Predicate<URI> hostAllowed, ScheduledExecutorService timeoutScheduler) {
        this.client = client;
        this.hostAllowed = hostAllowed;
        this.timeoutScheduler = timeoutScheduler;
    }

    @GetMapping("/api/image-proxy")
    public ResponseEntity<byte[]> proxy(@RequestParam(defaultValue = "") String url,
                                        @RequestParam(defaultValue = "") String src) {
        String cleanUrl = url == null ? "" : url.strip();
        if (cleanUrl.isEmpty() || cleanUrl.length() > 2048) {
            return ResponseEntity.badRequest().build();
        }
        URI target;
        try {
            target = URI.create(cleanUrl);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        if (!HtmlHandler.isHttpUrl(target) || !hostAllowed.test(target)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        Integer cachedFail = failedUrls.get(cleanUrl);
        if (cachedFail != null) {
            return ResponseEntity.status(cachedFail).build();
        }
        boolean acquired = false;
        try {
            acquired = slots.tryAcquire(2, TimeUnit.SECONDS);
            if (!acquired) {
                return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).build();
            }
            String referer = chooseReferer(target, src);
            ProxyResult res = fetchImage(target, referer);
            // 若帶 Referer 被拒（部分站只允許空 Referer 但設了 CORP: same-origin），補試一次無 Referer
            if (!res.ok() && referer != null && (res.status() == 403 || res.status() == 401)) {
                res = fetchImage(target, null);
            }
            if (!res.ok()) {
                int failStatus = res.status() == 404 || res.status() == 410 ? HttpStatus.NOT_FOUND.value() : HttpStatus.BAD_GATEWAY.value();
                failedUrls.put(cleanUrl, failStatus);
                return ResponseEntity.status(failStatus).build();
            }
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType(res.contentType()));
            headers.setCacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic());
            headers.set("X-Content-Type-Options", "nosniff");
            return new ResponseEntity<>(res.bytes(), headers, HttpStatus.OK);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        } finally {
            if (acquired) slots.release();
        }
    }

    /** 依圖片主機與來源頁決定最合適的 Referer（只取公開 http/https 網址）。 */
    static String chooseReferer(URI imageUri, String sourcePageUrl) {
        String host = imageUri.getHost() == null ? "" : imageUri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("i.pximg.net") || host.endsWith(".pximg.net")) return "https://www.pixiv.net/";
        if (host.equals("sinaimg.cn") || host.endsWith(".sinaimg.cn")) return "https://weibo.com/";
        if (host.equals("hdslb.com") || host.endsWith(".hdslb.com")) return "https://www.bilibili.com/";
        if (host.equals("pstatic.net") || host.endsWith(".pstatic.net")) return "https://www.naver.com/";
        if (host.equals("static.wikia.nocookie.net") || host.endsWith(".wikia.nocookie.net")) {
            if (isSafeReferer(sourcePageUrl)) return sourcePageUrl.strip();
            return "https://www.fandom.com/";
        }
        if (isSafeReferer(sourcePageUrl)) {
            return sourcePageUrl.strip();
        }
        String scheme = imageUri.getScheme() == null ? "https" : imageUri.getScheme().toLowerCase(Locale.ROOT);
        return scheme + "://" + host + "/";
    }

    private static boolean isSafeReferer(String url) {
        if (url == null || url.isBlank() || url.length() > 1024) return false;
        try {
            URI u = URI.create(url.strip());
            return HtmlHandler.isHttpUrl(u);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private record ProxyResult(boolean ok, int status, String contentType, byte[] bytes) {}

    private ProxyResult fetchImage(URI startUri, String referer) throws InterruptedException {
        URI uri = startUri;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            if (!HtmlHandler.isHttpUrl(uri) || !hostAllowed.test(uri)) {
                return new ProxyResult(false, 403, "", null);
            }
            HttpRequest.Builder req = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", BROWSER_UA)
                    .header("Accept", IMAGE_ACCEPT);
            if (referer != null && !referer.isBlank()) {
                req.header("Referer", referer);
            }
            HttpResponse<InputStream> response;
            try {
                response = client.send(req.GET().build(), HttpResponse.BodyHandlers.ofInputStream());
            } catch (InterruptedException e) {
                throw e;
            } catch (IOException | IllegalArgumentException e) {
                return new ProxyResult(false, 502, "", null);
            }
            int status = response.statusCode();
            if (status >= 300 && status < 400) {
                closeQuietly(response.body());
                String loc = response.headers() == null ? null : response.headers().firstValue("Location").orElse(null);
                if (loc == null) return new ProxyResult(false, 502, "", null);
                try {
                    uri = uri.resolve(loc);
                } catch (IllegalArgumentException e) {
                    return new ProxyResult(false, 502, "", null);
                }
                continue;
            }
            if (status != 200) {
                closeQuietly(response.body());
                return new ProxyResult(false, status, "", null);
            }
            String rawCt = response.headers() == null ? "" : response.headers().firstValue("Content-Type").orElse("");
            String mime = rawCt.split(";")[0].strip().toLowerCase(Locale.ROOT);
            byte[] bytes = readBounded(response.body(), READ_TIMEOUT_MS);
            if (bytes == null || bytes.length == 0) {
                return new ProxyResult(false, 502, "", null);
            }
            String verifiedMime = verifyRasterImageMime(mime, bytes);
            if (verifiedMime == null) {
                return new ProxyResult(false, 415, "", null);
            }
            return new ProxyResult(true, 200, verifiedMime, bytes);
        }
        return new ProxyResult(false, 502, "", null);
    }

    /** 驗證回應確實為點陣圖片（排除 text/html 與 image/svg+xml，避免 XSS），亦支援 octet-stream 依檔頭辨識。 */
    static String verifyRasterImageMime(String declaredMime, byte[] bytes) {
        String sniffed = sniffImageMime(bytes);
        if (sniffed != null) {
            return sniffed;
        }
        if (ALLOWED_IMAGE_TYPES.contains(declaredMime)) {
            return declaredMime.equals("image/jpg") ? "image/jpeg" : declaredMime;
        }
        return null;
    }

    private static String sniffImageMime(byte[] b) {
        if (b == null || b.length < 4) return null;
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "image/jpeg";
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') return "image/gif";
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        if (b.length >= 12 && b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p'
                && ((b[8] == 'a' && b[9] == 'v' && b[10] == 'i' && b[11] == 'f')
                        || (b[8] == 'a' && b[9] == 'v' && b[10] == 'i' && b[11] == 's'))) return "image/avif";
        if (b[0] == 'B' && b[1] == 'M') return "image/bmp";
        return null;
    }

    private byte[] readBounded(InputStream rawIn, long timeoutMs) {
        if (rawIn == null) return null;
        AtomicBoolean timedOut = new AtomicBoolean(false);
        long deadlineNanos = System.nanoTime() + Math.max(1L, timeoutMs) * 1_000_000L;
        ScheduledFuture<?> guard = timeoutScheduler.schedule(() -> {
            timedOut.set(true);
            closeQuietly(rawIn);
        }, Math.max(1L, timeoutMs), TimeUnit.MILLISECONDS);
        try (InputStream in = rawIn) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int total = 0;
            int n;
            while ((n = in.read(buf)) != -1) {
                if (timedOut.get() || System.nanoTime() > deadlineNanos) return null;
                total += n;
                if (total > MAX_BYTES) return null;
                out.write(buf, 0, n);
            }
            return timedOut.get() ? null : out.toByteArray();
        } catch (IOException e) {
            return null;
        } finally {
            guard.cancel(false);
        }
    }

    private static void closeQuietly(InputStream in) {
        try {
            if (in != null) in.close();
        } catch (IOException ignored) {
            // ignore
        }
    }
}
