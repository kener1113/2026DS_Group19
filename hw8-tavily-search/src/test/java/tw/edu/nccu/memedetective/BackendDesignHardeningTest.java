package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpHeaders;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;
import tw.edu.nccu.memedetective.eval.EvalStore;
import tw.edu.nccu.memedetective.eval.EvaluationRunner;
import tw.edu.nccu.memedetective.image.*;
import tw.edu.nccu.memedetective.ranking.*;

@SpringBootTest
class BackendDesignHardeningTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private TavilySearchService mockedTavily;
    @MockitoBean
    private HtmlHandler mockedHtml;

    @SuppressWarnings("unchecked")
    private static HttpResponse<InputStream> streamResp(int status, String ct, InputStream body, String location) {
        HttpResponse<InputStream> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(status);
        when(r.body()).thenReturn(body);
        Map<String, List<String>> h = new java.util.HashMap<>();
        if (ct != null) h.put("Content-Type", List.of(ct));
        if (location != null) h.put("Location", List.of(location));
        when(r.headers()).thenReturn(HttpHeaders.of(h, (a, b) -> true));
        return r;
    }

    @Test
    void diversityDecayIsExplicitAndFormulaMatchesFinalScore() throws Exception {
        when(mockedHtml.fetch(anyString())).thenAnswer(i -> FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "403"));
        String q = "cat meme";
        List<ImageCandidate> cs = List.of(
                new ImageCandidate("https://blog.test/1.jpg", "https://blog.test/post", "Cat Meme", "funny cat meme", 1, 1, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://blog.test/2.jpg", "https://blog.test/post", "Cat Meme", "funny cat meme", 2, 1, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://blog.test/3.jpg", "https://blog.test/post", "Cat Meme", "funny cat meme", 3, 1, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://blog.test/4.jpg", "https://blog.test/post", "Cat Meme", "funny cat meme", 4, 1, q, ImageCandidate.Origin.RESULT_PAGE));
        ImageSearchResult res = new ImageSearchResult(q, cs, 1, 1, 0, 0);
        ImageRanking ranking = new ImageRanker(mockedHtml).rank(res, 1.0, 1.0, true);

        for (RankedImage img : ranking.images()) {
            double expected = (img.p() + ranking.lambda() * img.k() + ranking.mu() * img.v() + img.memeBoost() + img.anchorBoost())
                    * img.noisePenalty() * img.diversityDecay();
            assertEquals(expected, img.finalScore(), 1e-9, "公式左右必須完全相等");
        }
        assertEquals(List.of(1.0, 0.85, 0.72, 0.62), ranking.images().stream().map(RankedImage::diversityDecay).toList());

        when(mockedTavily.searchImages(q, ImageSearchController.MAX_RESULTS)).thenReturn(res);
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", q).param("rerank", "legacy"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("同來源頁多樣性衰減 ×0.85")));
    }

    @Test
    void siteRankingMemeFirstBlocksZeroTopicPortalStuffing() {
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetchRobotsTxt(any())).thenReturn("");
        when(html.fetch("https://knowyourmeme.com/memes")).thenReturn(new FetchedPage(
                "https://knowyourmeme.com/memes", "https://knowyourmeme.com/memes", FetchStatus.OK, 200,
                "Popular Memes | Know Your Meme", "meme ".repeat(30), "", List.of()));
        when(html.fetch("https://catblog.test/crying")).thenReturn(new FetchedPage(
                "https://catblog.test/crying", "https://catblog.test/crying", FetchStatus.OK, 200,
                "Crying Cat Origin", "cat cat cat meme meme", "", List.of()));

        List<PageTree> ranked = new SiteExplorer(html).rankSites(
                List.of("https://knowyourmeme.com/memes", "https://catblog.test/crying"),
                List.of(new Keyword("cat", 1.0), new Keyword("meme", QueryTerms.GENRE_WEIGHT)),
                SiteExplorer.Limits.DEFAULT, true);

        assertEquals("catblog.test", ranked.get(0).getHost(), "命中主題詞的網站應排在零主題詞刷分梗圖站前面");
        assertTrue(ranked.get(1).getPenaltyReason().contains("未命中主題詞"), ranked.get(1).getPenaltyReason());
    }

    @Test
    @SuppressWarnings("unchecked")
    void htmlHandlerBodyReadTimeoutPreventsSlowStreamHang() throws Exception {
        CountDownLatch closed = new CountDownLatch(1);
        InputStream slowStream = new InputStream() {
            @Override
            public int read() throws IOException {
                try {
                    closed.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                throw new IOException("stream closed by timeout guard");
            }
            @Override
            public void close() {
                closed.countDown();
            }
        };
        HttpClient client = mock(HttpClient.class);
        HttpResponse<InputStream> slowResp = streamResp(200, "text/html", slowStream, null);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn((HttpResponse) slowResp);

        var ctor = HtmlHandler.class.getDeclaredConstructor(
                HttpClient.class, java.util.function.Predicate.class,
                Class.forName("tw.edu.nccu.memedetective.ranking.HtmlHandler$RecentPageCache"),
                long.class, java.util.concurrent.ScheduledExecutorService.class);
        ctor.setAccessible(true);
        HtmlHandler handler = (HtmlHandler) ctor.newInstance(
                client, (java.util.function.Predicate<URI>) u -> true, null, 120L, BackendExecutors.shared().timeoutScheduler());

        long start = System.currentTimeMillis();
        FetchedPage page = handler.fetch("https://slow.test/hang");
        long elapsed = System.currentTimeMillis() - start;

        assertEquals(FetchStatus.TIMEOUT, page.status());
        assertTrue(page.message().contains("逾時"));
        assertTrue(elapsed < 2000, "慢速 body 讀取應於逾時內中止，實際耗時 " + elapsed + "ms");
    }

    @Test
    @SuppressWarnings("unchecked")
    void tavilyFatalErrorsFastFailWithoutRedundantRetries() throws Exception {
        HttpClient c429 = mock(HttpClient.class);
        HttpResponse<String> r429 = mock(HttpResponse.class);
        when(r429.statusCode()).thenReturn(429);
        when(c429.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r429);
        var e429 = assertThrows(TavilySearchService.SearchException.class,
                () -> new TavilySearchService("key", true, c429).search("cat"));
        assertFalse(e429.isRetryable(), "429 額度滿不應視為可降級重試錯誤");

        HttpClient c400 = mock(HttpClient.class);
        HttpResponse<String> r400 = mock(HttpResponse.class);
        when(r400.statusCode()).thenReturn(400);
        when(c400.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r400);
        var e400 = assertThrows(TavilySearchService.SearchException.class,
                () -> new TavilySearchService("key", true, c400).search("%%%"));
        assertTrue(e400.isRetryable(), "400 單一查詢錯誤應允許降級重試原查詢");

        // /sites 收到非 retryable 429 時，必須只呼叫一次 Tavily 就立刻回報錯誤，不可串行重打 4 次
        when(mockedTavily.search(anyString(), anyInt(), anyList()))
                .thenThrow(new TavilySearchService.SearchException("額度已滿", false));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/sites").param("q", "doge"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("額度已滿")));
        verify(mockedTavily, times(1)).search(anyString(), anyInt(), anyList());
        verify(mockedTavily, times(0)).search(anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    void htmlHandlerNegativeCacheAndRobotsRedirectWorkSafely() throws Exception {
        HttpClient client = mock(HttpClient.class);
        when(client.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(inv -> {
            HttpRequest req = inv.getArgument(0);
            String u = req.uri().toString();
            if (u.equals("https://fail.test/403")) {
                return streamResp(403, "text/html", new ByteArrayInputStream("denied".getBytes()), null);
            }
            if (u.equals("http://example.test/robots.txt")) {
                return streamResp(301, null, new ByteArrayInputStream(new byte[0]), "https://www.example.test/robots.txt");
            }
            if (u.equals("https://www.example.test/robots.txt")) {
                return streamResp(200, "text/plain", new ByteArrayInputStream("User-agent: *\nDisallow: /private".getBytes(StandardCharsets.UTF_8)), null);
            }
            if (u.equals("https://evil.test/robots.txt")) {
                return streamResp(302, null, new ByteArrayInputStream(new byte[0]), "http://internal.test/robots.txt");
            }
            return streamResp(404, "text/html", new ByteArrayInputStream(new byte[0]), null);
        });

        AtomicLong now = new AtomicLong(10_000L);
        var cacheClass = Class.forName("tw.edu.nccu.memedetective.ranking.HtmlHandler$RecentPageCache");
        var cacheCtor = cacheClass.getDeclaredConstructor(int.class, long.class, java.util.function.LongSupplier.class);
        cacheCtor.setAccessible(true);
        Object cache = cacheCtor.newInstance(10, 300_000L, (java.util.function.LongSupplier) now::get);

        var hCtor = HtmlHandler.class.getDeclaredConstructor(HttpClient.class, java.util.function.Predicate.class, cacheClass);
        hCtor.setAccessible(true);
        HtmlHandler handler = (HtmlHandler) hCtor.newInstance(
                client, (java.util.function.Predicate<URI>) u -> !"internal.test".equals(u.getHost()), cache);

        // 負快取：60 秒內不重打 403
        assertEquals(FetchStatus.HTTP_ERROR, handler.fetch("https://fail.test/403").status());
        assertEquals(FetchStatus.HTTP_ERROR, handler.fetch("https://fail.test/403").status());
        verify(client, times(1)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));
        now.addAndGet(61_000L);
        assertEquals(FetchStatus.HTTP_ERROR, handler.fetch("https://fail.test/403").status());
        verify(client, times(2)).send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class));

        // robots.txt 正常跟隨 301，但拒絕重導到內網主機
        String robots = handler.fetchRobotsTxt(URI.create("http://example.test/page"));
        assertNotNull(robots);
        assertTrue(robots.contains("Disallow: /private"));
        assertNull(handler.fetchRobotsTxt(URI.create("https://evil.test/page")));
    }

    @Test
    void queryTermsConsistentAcrossEndpointsAndMemeFirstToggleRespected() {
        assertEquals(List.of("猫", "ミーム", "面白い"), QueryTerms.keywordsFromQuery("猫ミーム面白い"));

        HtmlHandler offline = mock(HtmlHandler.class);
        when(offline.fetch(anyString())).thenAnswer(i -> FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "403"));
        String q = "cat";
        List<ImageCandidate> cs = List.of(
                new ImageCandidate("https://www.dictionary.com/img/cat.jpg", "https://www.dictionary.com/browse/cat",
                        "Cat Definition", "A cat illustration", 1, 1, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://i.imgflip.com/cat.jpg", "https://imgflip.com/memetemplate/cat",
                        "Cat meme template", "A cat meme", 2, 2, q, ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://site.test/logo.png", "https://site.test/", "Cat", "site logo", 3, 3, q, ImageCandidate.Origin.RESULT_PAGE));

        ImageRanking rawMode = new ImageRanker(offline).rank(new ImageSearchResult(q, cs, 3, 3, 0, 0), 1.0, 1.0, false);
        assertTrue(rawMode.images().stream().noneMatch(RankedImage::hasMemeBoost), "memeFirst=false 時不應給予 M 梗圖加權");
        RankedImage dictImg = rawMode.images().stream().filter(i -> i.candidate().imageUrl().contains("dictionary.com")).findFirst().orElseThrow();
        RankedImage logoImg = rawMode.images().stream().filter(i -> i.candidate().imageUrl().contains("logo.png")).findFirst().orElseThrow();
        assertFalse(dictImg.isNoise(), "memeFirst=false 時不套用字典降權");
        assertTrue(logoImg.isNoise(), "memeFirst=false 時仍保留 logo 等技術性介面雜訊過濾");
    }

    @Test
    void ttlLruCacheDemoNormalizationAndEvalDualQueryRrf(@TempDir Path dir) throws Exception {
        // 泛型 TtlLruCache 驗證
        AtomicLong clk = new AtomicLong(0);
        TtlLruCache<String, String> lru = new TtlLruCache<>(2, 100, clk::get);
        lru.put("k1", "v1");
        lru.put("k2", "v2");
        assertEquals("v1", lru.get("k1"));
        lru.put("k3", "v3");
        assertNull(lru.get("k2"));
        clk.set(150);
        assertNull(lru.get("k1"));

        // DemoCache 網址正規化重播（錄製帶結尾斜線、重播不帶斜線仍命中）
        Path demoDir = dir.resolve("demo");
        DemoCache replay = new DemoCache(DemoCache.Mode.REPLAY, demoDir);
        replay.put("page", SiteExplorer.normalize("https://norm.test/post/"),
                "{\"status\":\"OK\",\"httpStatus\":200,\"finalUrl\":\"https://norm.test/post/\",\"message\":\"\",\"html\":\"<title>OK</title>\"}");
        HtmlHandler h = new HtmlHandler();
        h.setDemoCache(replay);
        assertEquals("OK", h.fetch("https://norm.test/post").title());

        // EvaluationRunner 支援雙查詢 RRF capture 與評估
        Path evalDir = dir.resolve("eval");
        Files.createDirectories(evalDir);
        Files.writeString(evalDir.resolve("cases.json"),
                "[{\"id\":\"c02\",\"query\":\"this is fine\",\"target\":\"burning dog\"}]");
        String origJson = """
                {"images":[{"url":"https://news.test/fine-weather.jpg","description":"a sunny day"}],
                 "results":[{"url":"https://news.test/a","title":"Fine weather","images":[]}]}""";
        String memeJson = """
                {"images":[{"url":"https://i.imgflip.com/this-is-fine.jpg","description":"dog in fire this is fine meme"}],
                 "results":[{"url":"https://imgflip.com/m/fine","title":"This Is Fine Meme","images":[]}]}""";

        TavilySearchService tv = mock(TavilySearchService.class);
        ObjectMapper om = new ObjectMapper();
        when(tv.imageSearchJson("this is fine", EvaluationRunner.MAX_RESULTS)).thenReturn(om.readTree(origJson));
        when(tv.imageSearchJson("this is fine meme", EvaluationRunner.MAX_RESULTS)).thenReturn(om.readTree(memeJson));
        HtmlHandler hh = mock(HtmlHandler.class);
        when(hh.fetchWithHtml(anyString())).thenAnswer(i -> new HtmlHandler.PageWithHtml(
                FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "403"), null));

        EvalStore store = new EvalStore(evalDir);
        EvaluationRunner runner = new EvaluationRunner(store);
        runner.capture(tv, hh, false);
        assertTrue(store.hasMemeTavily("c02"));

        Files.writeString(evalDir.resolve("labels.json"),
                "{\"c02\":{\"https://i.imgflip.com/this-is-fine.jpg\":\"EXACT\",\"https://news.test/fine-weather.jpg\":\"NO\"}}");
        String md = runner.evaluate();
        assertTrue(md.contains("雙查詢 RRF + 重排 λ=0.4 μ=0.6"), md);
        assertTrue(md.contains("| c02 | 1 | 2 | false | true | 1 | 1 | 已配對 |"), md);
        String csv = Files.readString(evalDir.resolve("results.csv"));
        assertTrue(csv.contains("\"API 原始順位\",0,0"), csv);
        assertTrue(csv.contains("\"雙查詢 RRF + 重排 λ=0.4 μ=0.6\",1,1"), csv);
    }
}
