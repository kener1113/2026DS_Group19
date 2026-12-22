package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HtmlHandlerTest {
    @SuppressWarnings("unchecked")
    private static HttpResponse<InputStream> response(int status, String contentType, byte[] body, String location) {
        HttpResponse<InputStream> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(status);
        when(r.body()).thenReturn(new ByteArrayInputStream(body));
        Map<String, List<String>> h = new java.util.HashMap<>();
        if (contentType != null) h.put("Content-Type", List.of(contentType));
        if (location != null) h.put("Location", List.of(location));
        when(r.headers()).thenReturn(HttpHeaders.of(h, (a, b) -> true));
        return r;
    }

    private static HtmlHandler handler(HttpClient client) {
        return new HtmlHandler(client, uri -> !"internal.test".equals(uri.getHost()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void extractsVisibleTextWithoutScriptsAndCountsCorrectly() throws Exception {
        String html = "<html><head><title>Cat meme</title><style>.cat{}</style></head><body>"
                + "<p>A woman yells at a cat.</p><script>var cat='cat cat cat';</script>"
                + "<noscript>cat</noscript><p>meme meme meme</p></body></html>";
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> r = response(200, "text/html; charset=utf-8", html.getBytes(StandardCharsets.UTF_8), null);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) r);

        FetchedPage page = handler(c).fetch("https://example.com/cat");
        assertTrue(page.ok());
        assertEquals("Cat meme", page.title());
        assertFalse(page.text().contains("var"));
        // 標題 1 次 + 內文 1 次；script/style/noscript 內的 cat 不算
        assertEquals(2, KeywordCounter.count(page.text(), "cat"));
        assertEquals(1, KeywordCounter.count(page.text(), "woman"));
        assertEquals(4, KeywordCounter.count(page.text(), "meme"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void followsRedirectButRechecksHost() throws Exception {
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> redirect = response(302, null, new byte[0], "http://internal.test/admin");
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) redirect);
        FetchedPage page = handler(c).fetch("https://example.com/");
        assertEquals(FetchStatus.BLOCKED_HOST, page.status());
        verify(c, never()).send(argThat(req -> "internal.test".equals(req.uri().getHost())), any(HttpResponse.BodyHandler.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void reportsFailuresInsteadOfInventingText() throws Exception {
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> r403 = response(403, "text/html", "blocked".getBytes(), null);
        HttpResponse<InputStream> png = response(200, "image/png", new byte[10], null);
        HttpResponse<InputStream> big = response(200, "text/html", new byte[HtmlHandler.MAX_BYTES + 1], null);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) r403);
        FetchedPage forbidden = handler(c).fetch("https://example.com/");
        assertEquals(FetchStatus.HTTP_ERROR, forbidden.status());
        assertEquals(403, forbidden.httpStatus());
        assertEquals("", forbidden.text());

        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) png);
        assertEquals(FetchStatus.NOT_HTML, handler(c).fetch("https://example.com/a.png").status());

        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) big);
        assertEquals(FetchStatus.TOO_LARGE, handler(c).fetch("https://example.com/big").status());

        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenThrow(new HttpTimeoutException("t"));
        assertEquals(FetchStatus.TIMEOUT, handler(c).fetch("https://example.com/slow").status());
    }

    @Test
    void rejectsBadSchemesAndPrivateHosts() {
        HttpClient c = mock(HttpClient.class);
        assertEquals(FetchStatus.INVALID_URL, handler(c).fetch("file:///etc/passwd").status());
        assertEquals(FetchStatus.INVALID_URL, handler(c).fetch("https://user@example.com/").status());
        assertEquals(FetchStatus.INVALID_URL, handler(c).fetch("not a url").status());
        assertFalse(HtmlHandler.isPublicHost(URI.create("http://127.0.0.1/")));
        assertFalse(HtmlHandler.isPublicHost(URI.create("http://192.168.1.1/")));
        assertFalse(HtmlHandler.isPublicHost(URI.create("http://[::1]/")));
    }

    @Test
    void extractsAbsoluteHttpLinksInOrderWithoutFragments() {
        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(
                "<a href='/a'>a</a><a href='b?x=1#top'>b</a><a href='/a#again'>dup</a>"
                + "<a href='mailto:x@y.z'>m</a><a href='javascript:void(0)'>j</a><a href='https://other.test/'>o</a>",
                "https://site.test/dir/");
        assertEquals(List.of("https://site.test/a", "https://site.test/dir/b?x=1", "https://other.test/"),
                HtmlHandler.extractLinks(doc));
    }

    @Test
    @SuppressWarnings("unchecked")
    void robotsTxtOnlyReturnedFor200() throws Exception {
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> ok = response(200, "text/plain", "User-agent: *\nDisallow: /x".getBytes(), null);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) ok);
        assertEquals("User-agent: *\nDisallow: /x", handler(c).fetchRobotsTxt(URI.create("https://example.com/deep/page")));
        verify(c).send(argThat(r -> r.uri().toString().equals("https://example.com/robots.txt")), any(HttpResponse.BodyHandler.class));

        HttpResponse<InputStream> missing = response(404, "text/html", new byte[0], null);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) missing);
        assertEquals(null, handler(c).fetchRobotsTxt(URI.create("https://example.com/")));
    }

    @Test
    void extractsImageAltCaptionNearbyAndSize() {
        org.jsoup.nodes.Document doc = org.jsoup.Jsoup.parse(
                "<figure><img src='/a.jpg' alt='白貓 蛤' width='600' height='400'><figcaption>原版蛤貓</figcaption></figure>"
                + "<p>這張是 <img data-src='/b.png' title='第二張'> 的說明</p>"
                + "<img srcset='/c-1x.jpg 1x, /c-2x.jpg 2x'><img src='/a.jpg' alt='dup'>",
                "https://site.test/post/");
        List<ImageContext> imgs = HtmlHandler.extractImages(doc);
        assertEquals(3, imgs.size());
        assertEquals(new ImageContext("https://site.test/a.jpg", "白貓 蛤", "", "原版蛤貓", "", 600, 400), imgs.get(0));
        assertEquals("https://site.test/b.png", imgs.get(1).src());
        assertEquals("第二張", imgs.get(1).title());
        assertEquals("這張是 的說明", imgs.get(1).nearby());
        assertEquals("https://site.test/c-1x.jpg", imgs.get(2).src());
    }

    @Test
    @SuppressWarnings("unchecked")
    void recentPageCacheReusesSuccessfulFetchesUntilExpired() throws Exception {
        HttpClient c = mock(HttpClient.class);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(inv -> response(200, "text/html", "<html><title>T</title><body>hi</body></html>".getBytes(), null));
        long[] now = {1000L};
        HtmlHandler h = new HtmlHandler(c, u -> true, new HtmlHandler.RecentPageCache(10, 5000L, () -> now[0]));
        assertEquals("T", h.fetch("https://cache.test/").title());
        assertEquals("T", h.fetch("https://cache.test/").title());
        verify(c, org.mockito.Mockito.times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        now[0] += 6000L;
        assertEquals("T", h.fetch("https://cache.test/").title());
        verify(c, org.mockito.Mockito.times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void decompressesGzipHtmlResponseTransparently() throws Exception {
        String html = "<html><head><title>Gzip Meme</title></head><body><p>this is fine dog</p></body></html>";
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        try (java.util.zip.GZIPOutputStream gz = new java.util.zip.GZIPOutputStream(bos)) {
            gz.write(html.getBytes(StandardCharsets.UTF_8));
        }
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(200);
        when(r.body()).thenReturn(new ByteArrayInputStream(bos.toByteArray()));
        when(r.headers()).thenReturn(HttpHeaders.of(Map.of(
                "Content-Type", List.of("text/html; charset=utf-8"),
                "Content-Encoding", List.of("gzip")), (a, b) -> true));
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn((HttpResponse) r);

        FetchedPage page = handler(c).fetch("https://gzip.test/page");
        assertTrue(page.ok());
        assertEquals("Gzip Meme", page.title());
        assertTrue(page.text().contains("this is fine dog"));
        verify(c).send(argThat(req -> req.headers().firstValue("Accept-Encoding").orElse("").contains("gzip")),
                any(HttpResponse.BodyHandler.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void retriesWithoutAcceptEncodingWhenCompressed403Returned() throws Exception {
        HttpClient c = mock(HttpClient.class);
        HttpResponse<InputStream> compressed403 = mock(HttpResponse.class);
        when(compressed403.statusCode()).thenReturn(403);
        when(compressed403.body()).thenReturn(new ByteArrayInputStream(new byte[0]));
        when(compressed403.headers()).thenReturn(HttpHeaders.of(Map.of(
                "Content-Type", List.of("text/html"),
                "Content-Encoding", List.of("gzip")), (a, b) -> true));
        HttpResponse<InputStream> plain200 = response(200, "text/html; charset=utf-8",
                "<html><head><title>Rescued</title></head><body>ok</body></html>".getBytes(StandardCharsets.UTF_8), null);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(inv -> {
            HttpRequest req = inv.getArgument(0);
            return req.headers().firstValue("Accept-Encoding").isPresent() ? compressed403 : plain200;
        });

        FetchedPage page = handler(c).fetch("https://waf.test/page");
        assertTrue(page.ok());
        assertEquals("Rescued", page.title());
    }
}
