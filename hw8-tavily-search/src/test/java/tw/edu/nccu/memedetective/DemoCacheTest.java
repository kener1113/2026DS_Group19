package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

class DemoCacheTest {
    @SuppressWarnings("unchecked")
    private static HttpClient client(String body) throws Exception {
        HttpClient c = mock(HttpClient.class);
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(200);
        when(r.body()).thenReturn(body);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r);
        return c;
    }

    @Test
    void tavilyRecordThenReplayWithoutKeyOrNetwork(@TempDir Path dir) throws Exception {
        TavilySearchService live = new TavilySearchService("test-placeholder", true,
                client("{\"results\":[{\"title\":\"T\",\"url\":\"https://e.test/\",\"content\":\"c\"}]}"));
        live.setDemoCache(new DemoCache(DemoCache.Mode.RECORD, dir));
        assertEquals(1, live.search("蛤貓").size());

        // 重播：沒有 Key、HttpClient 也不會被呼叫
        TavilySearchService offline = new TavilySearchService("", true, mock(HttpClient.class));
        offline.setDemoCache(new DemoCache(DemoCache.Mode.REPLAY, dir));
        assertEquals("https://e.test/", offline.search("蛤貓").get(0).url());
        var e = assertThrows(TavilySearchService.SearchException.class, () -> offline.search("沒跑過的查詢"));
        assertTrue(e.getMessage().contains("沒有存檔"));

        // 存檔中不能有 Key
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path p : files.filter(Files::isRegularFile).toList()) assertFalse(Files.readString(p).contains("test-placeholder"), p.toString());
        }
    }

    @Test
    void pagesAndRobotsReplayFromCache(@TempDir Path dir) {
        DemoCache cache = new DemoCache(DemoCache.Mode.REPLAY, dir);
        cache.put("page", "https://a.test/", "{\"status\":\"OK\",\"httpStatus\":200,\"finalUrl\":\"https://a.test/\",\"message\":\"\","
                + "\"html\":\"<title>蛤貓</title><p>白貓 七彩背景</p><a href='/b'>b</a>\"}");
        cache.put("page", "https://down.test/", "{\"status\":\"HTTP_ERROR\",\"httpStatus\":503,\"finalUrl\":\"https://down.test/\",\"message\":\"HTTP 503\"}");
        cache.put("robots", "https://a.test/robots.txt", "User-agent: *\nDisallow: /x\n");
        HtmlHandler h = new HtmlHandler();
        h.setDemoCache(cache);
        FetchedPage ok = h.fetch("https://a.test/");
        assertEquals("蛤貓", ok.title());
        assertTrue(ok.text().contains("七彩背景"));
        assertEquals("https://a.test/b", ok.links().get(0));
        assertEquals(FetchStatus.HTTP_ERROR, h.fetch("https://down.test/").status());
        assertEquals(FetchStatus.NETWORK_ERROR, h.fetch("https://never.test/").status());
        assertTrue(h.fetchRobotsTxt(URI.create("https://a.test/")).contains("Disallow"));
        assertNull(h.fetchRobotsTxt(URI.create("https://never.test/")));
        assertTrue(h.fetchWithHtml("https://a.test/").html().contains("<title>"));
    }
}
