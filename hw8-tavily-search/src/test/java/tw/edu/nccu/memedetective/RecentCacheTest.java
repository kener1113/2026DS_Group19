package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

class RecentCacheTest {
    @Test
    void evictsLeastRecentlyUsedAndExpires() throws Exception {
        AtomicLong now = new AtomicLong(0);
        var c = new TavilySearchService.RecentCache(2, 1000, now::get);
        var json = new ObjectMapper().readTree("{\"results\":[]}");
        c.put("a", json);
        c.put("b", json);
        assertNotNull(c.get("a"));      // a 變成最近使用
        c.put("c", json);               // 擠掉最久沒用的 b
        assertNull(c.get("b"));
        assertNotNull(c.get("a"));
        now.set(2000);
        assertNull(c.get("a"));         // 過期
    }

    @SuppressWarnings("unchecked")
    @Test
    void repeatedQueryCallsTavilyOnce() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(200);
        when(r.body()).thenReturn("{\"results\":[{\"title\":\"T\",\"url\":\"https://e.test/\",\"content\":\"c\"}]}");
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r);
        TavilySearchService s = new TavilySearchService("test-placeholder", true, client);
        for (int i = 0; i < 20; i++) assertEquals(1, s.search("蛤貓").size());
        verify(client, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void concurrentIdenticalQueriesShareOneCall() throws Exception {
        HttpClient client = mock(HttpClient.class);
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(200);
        when(r.body()).thenReturn("{\"results\":[{\"title\":\"T\",\"url\":\"https://e.test/\",\"content\":\"c\"}]}");
        java.util.concurrent.CountDownLatch release = new java.util.concurrent.CountDownLatch(1);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(inv -> { release.await(); return r; });
        TavilySearchService s = new TavilySearchService("test-placeholder", true, client);
        var pool = java.util.concurrent.Executors.newFixedThreadPool(10);
        try {
            var fs = new java.util.ArrayList<java.util.concurrent.Future<Integer>>();
            for (int i = 0; i < 10; i++) fs.add(pool.submit(() -> s.search("doge").size()));
            Thread.sleep(300);
            release.countDown();
            for (var f : fs) assertEquals(1, f.get());
        } finally {
            pool.shutdownNow();
        }
        verify(client, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
    }

    @SuppressWarnings("unchecked")
    @Test
    void rejectedQueryAsksForAnotherKeywordAndDuplicatesAreDropped() throws Exception {
        HttpClient bad = mock(HttpClient.class);
        HttpResponse<String> r400 = mock(HttpResponse.class);
        when(r400.statusCode()).thenReturn(400);
        when(bad.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r400);
        var e = org.junit.jupiter.api.Assertions.assertThrows(TavilySearchService.SearchException.class,
                () -> new TavilySearchService("test-placeholder", true, bad).search("%%%"));
        org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().contains("請換個關鍵字"));

        HttpClient dup = mock(HttpClient.class);
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(200);
        when(r.body()).thenReturn("{\"results\":[{\"url\":\"https://m.test/a\"},{\"url\":\"https://m.test/a/\"},{\"url\":\"https://m.test/b\"}]}");
        when(dup.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r);
        assertEquals(2, new TavilySearchService("test-placeholder", true, dup).search("x").size());
    }
}
