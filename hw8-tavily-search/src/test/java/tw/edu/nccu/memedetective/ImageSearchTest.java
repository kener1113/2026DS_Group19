package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Flow;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.image.ImageSearchResult;

@SpringBootTest
class ImageSearchTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private TavilySearchService mocked;
    @MockitoBean
    private tw.edu.nccu.memedetective.ranking.HtmlHandler html;

    static final String JSON = """
            {"images":[{"url":"https://cdn.test/top.jpg","description":"白貓 蛤 七彩背景"},
                       {"url":"https://i.imgflip.test/fine.jpg","description":"dog in fire"},
                       {"url":"data:image/png;base64,xx"}],
             "results":[
              {"title":"This Is Fine | KYM","url":"https://kym.test/this-is-fine",
               "images":[{"url":"https://i.kym.test/fine.jpg","description":"A dog in a burning room"},
                         {"url":"javascript:alert(1)"},
                         {"url":"https://i.kym.test/fine.jpg","description":"duplicate on same page"}]},
              {"title":"No images","url":"https://blog.test/post"},
              {"title":"Imgflip","url":"https://imgflip.test/fine",
               "images":["https://i.imgflip.test/fine.jpg","https://i.kym.test/fine.jpg"]},
              {"title":"bad","url":"ftp://x.test/"}
             ]}""";

    @SuppressWarnings("unchecked")
    private static HttpClient client(String body) throws Exception {
        HttpClient c = mock(HttpClient.class);
        HttpResponse<String> r = mock(HttpResponse.class);
        when(r.statusCode()).thenReturn(200);
        when(r.body()).thenReturn(body);
        when(c.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(r);
        return c;
    }

    private static String bodyOf(HttpRequest req) {
        var sb = new StringBuilder();
        req.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>() {
            public void onSubscribe(Flow.Subscription s) { s.request(Long.MAX_VALUE); }
            public void onNext(ByteBuffer b) { sb.append(StandardCharsets.UTF_8.decode(b)); }
            public void onError(Throwable t) {}
            public void onComplete() {}
        });
        return sb.toString();
    }

    @Test
    @SuppressWarnings("unchecked")
    void pairsEachImageWithItsSourcePage() throws Exception {
        HttpClient c = client(JSON);
        ImageSearchResult r = new TavilySearchService("test-placeholder", true, c).searchImages("this is fine", 10);

        // 頂層圖片先列；第 2 張同時出現在 imgflip 結果網頁，所以補上來源頁；之後才是結果網頁擷取的圖片（去重）
        assertEquals(List.of("https://cdn.test/top.jpg", "https://i.imgflip.test/fine.jpg", "https://i.kym.test/fine.jpg",
                        "https://i.kym.test/fine.jpg"),
                r.candidates().stream().map(ImageCandidate::imageUrl).toList());
        assertEquals(List.of("", "https://imgflip.test/fine", "https://kym.test/this-is-fine", "https://imgflip.test/fine"),
                r.candidates().stream().map(ImageCandidate::sourcePageUrl).toList());
        assertEquals(List.of(ImageCandidate.Origin.TOP_LEVEL, ImageCandidate.Origin.TOP_LEVEL,
                        ImageCandidate.Origin.RESULT_PAGE, ImageCandidate.Origin.RESULT_PAGE),
                r.candidates().stream().map(ImageCandidate::origin).toList());
        assertEquals(List.of(1, 2, 3, 4), r.candidates().stream().map(ImageCandidate::apiRank).toList());
        assertEquals(List.of(0, 3, 1, 3), r.candidates().stream().map(ImageCandidate::resultRank).toList());
        assertEquals("白貓 蛤 七彩背景", r.candidates().get(0).apiDescription());
        assertEquals(false, r.candidates().get(0).hasSource());
        assertEquals(3, r.resultCount());
        assertEquals(2, r.resultsWithImages());
        assertEquals(2, r.topLevelImages());
        assertEquals(3, r.withSource());
        assertEquals(2, r.skippedUnsafeUrls()); // javascript: 與 data:

        var req = ArgumentCaptor.forClass(HttpRequest.class);
        verify(c).send(req.capture(), any(HttpResponse.BodyHandler.class));
        String body = bodyOf(req.getValue());
        assertTrue(body.contains("\"include_images\":true"), body);
        assertTrue(body.contains("\"include_image_descriptions\":true"), body);
    }

    @Test
    void topLevelImageFindsSourceByPostIdInResultUrl() throws Exception {
        String json = """
                {"images":[{"url":"https://www.tiktok.com/api/img/?itemId=6877119781133192450&location=0&aid=1988"},
                           {"url":"https://lookaside.fbsbx.com/lookaside/crawler/threads/DDtah7UTx4Y/0/image.jpg"},
                           {"url":"https://lookaside.fbsbx.com/lookaside/crawler/media/?media_id=10161452839471234"},
                           {"url":"https://i.ytimg.com/vi/abc/maxresdefault.jpg"}],
                 "results":[{"title":"林俊傑修煉愛情梗圖","url":"https://www.tiktok.com/@musingxer/video/6877119781133192450"},
                            {"title":"等我修煉好愛情","url":"https://www.threads.net/@cyhiao/post/DDtah7UTx4Y"},
                            {"title":"臉書迷因原圖","url":"https://www.facebook.com/photo/?fbid=10161452839471234&set=a.555666"},
                            {"title":"maxresdefault","url":"https://example.test/maxresdefault"}]}""";
        ImageSearchResult r = new TavilySearchService("test-placeholder", true, client(json)).searchImages("林俊傑", 10);
        assertEquals(List.of("https://www.tiktok.com/@musingxer/video/6877119781133192450",
                "https://www.threads.net/@cyhiao/post/DDtah7UTx4Y",
                "https://www.facebook.com/photo/?fbid=10161452839471234&set=a.555666", ""),
                r.candidates().stream().map(ImageCandidate::sourcePageUrl).toList());
        assertEquals("林俊傑修煉愛情梗圖", r.candidates().get(0).sourceTitle());
        assertEquals("圖片網址中的貼文 ID 與這個結果網址相同", r.candidates().get(0).sourceEvidence());
        assertEquals("臉書迷因原圖", r.candidates().get(2).sourceTitle());
        assertEquals("Facebook", r.candidates().get(2).embedPlatform());
        assertEquals(4, r.resultPages().size());
    }

    @Test
    void pairKeyNormalizesButKeepsDifferentSources() {
        assertEquals(ImageCandidate.pairKey("HTTPS://I.test/a.jpg", "https://p.test/x"),
                ImageCandidate.pairKey("https://i.test/a.jpg", "https://P.test/x"));
        assertTrue(!ImageCandidate.pairKey("https://i.test/a.jpg", "https://p.test/x")
                .equals(ImageCandidate.pairKey("https://i.test/a.jpg", "https://p.test/y")));
    }

    @Test
    void missingKeyIsFriendly() {
        var e = org.junit.jupiter.api.Assertions.assertThrows(TavilySearchService.SearchException.class,
                () -> new TavilySearchService("", true).searchImages("x", 5));
        assertTrue(e.getMessage().contains("TAVILY_API_KEY"));
    }

    @Test
    void orderLabelSaysRrfOnlyWhenFusionActuallyRan() throws Exception {
        when(mocked.searchImages("huh cat", ImageSearchController.MAX_RESULTS)).thenReturn(new ImageSearchResult("huh cat",
                List.of(new ImageCandidate("https://cdn.test/orig.jpg", "", "", "a cat", 1, 0, "huh cat", ImageCandidate.Origin.TOP_LEVEL)),
                1, 0, 1, 0));
        when(mocked.searchImages("huh cat meme", ImageSearchController.MAX_RESULTS)).thenReturn(new ImageSearchResult("huh cat meme",
                List.of(new ImageCandidate("https://cdn.test/meme.jpg", "", "", "huh cat meme", 1, 0, "huh cat meme", ImageCandidate.Origin.TOP_LEVEL)),
                1, 0, 1, 0));
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        // 觸發 RRF：標成融合順位，不能叫原始順位
        mvc.perform(get("/images").param("q", "huh cat").param("rerank", "api"))
                .andExpect(content().string(containsString("<h2>RRF 融合順位</h2>")))
                .andExpect(content().string(not(containsString("<h2>Tavily 原始順位</h2>"))));
        // 關閉梗圖優先：只有原查詢，才是 Tavily 原始順位
        mvc.perform(get("/images").param("q", "huh cat").param("rerank", "api").param("memeFirst", "false"))
                .andExpect(content().string(containsString("<h2>Tavily 原始順位</h2>")))
                .andExpect(content().string(not(containsString("<h2>RRF 融合順位</h2>"))));
    }

    @Test
    void pageShowsImagesSourcesAndHonestCounts() throws Exception {
        when(mocked.searchImages("this is fine", ImageSearchController.MAX_RESULTS)).thenReturn(new ImageSearchResult("this is fine",
                List.of(new ImageCandidate("https://i.kym.test/fine.jpg", "https://kym.test/this-is-fine", "This Is Fine | KYM",
                        "A dog <b>in</b> fire", 1, 1, "this is fine", ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://cdn.test/cat.jpg", "", "", "白貓", 2, 0, "this is fine", ImageCandidate.Origin.TOP_LEVEL)),
                3, 1, 4, 0));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "this is fine").param("rerank", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<h2>Tavily 原始順位</h2>")))
                .andExpect(content().string(containsString("src=\"https://i.kym.test/fine.jpg\"")))
                .andExpect(content().string(containsString("href=\"https://kym.test/this-is-fine\"")))
                .andExpect(content().string(containsString("1/3 筆結果網頁有附圖")))
                .andExpect(content().string(containsString("頂層 4 張")))
                .andExpect(content().string(containsString("1 張有來源頁")))
                .andExpect(content().string(containsString("來源頁：Missing（Tavily 未提供）")))
                .andExpect(content().string(containsString("Tavily 描述（非網頁原文）")))
                .andExpect(content().string(not(containsString("<b>in</b>"))));
    }

    @Test
    void rerankedPageShowsScoreBreakdownTermsAndMissing() throws Exception {
        when(html.fetch(org.mockito.ArgumentMatchers.anyString())).thenAnswer(i -> tw.edu.nccu.memedetective.ranking.FetchedPage
                .failure(i.getArgument(0), tw.edu.nccu.memedetective.ranking.FetchStatus.HTTP_ERROR, 403, "HTTP 403"));
        when(mocked.searchImages("白貓 蛤", ImageSearchController.MAX_RESULTS)).thenReturn(new ImageSearchResult("白貓 蛤", List.of(
                new ImageCandidate("https://cdn.test/a.jpg", "", "", "A white cat", 1, 0, "白貓 蛤", ImageCandidate.Origin.TOP_LEVEL),
                new ImageCandidate("https://cdn.test/b.jpg", "", "", "白貓頭上有「蛤」字", 2, 0, "白貓 蛤", ImageCandidate.Origin.TOP_LEVEL),
                new ImageCandidate("https://cdn.test/site_logo.png", "https://p.test/", "白貓 蛤 梗圖", "", 3, 1, "白貓 蛤", ImageCandidate.Origin.RESULT_PAGE)),
                1, 1, 2, 0));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "白貓 蛤").param("rerank", "legacy"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("重排結果")))
                .andExpect(content().string(containsString("原 #2 ↑1")))
                .andExpect(content().string(containsString("white cat")))
                .andExpect(content().string(containsString("Missing（沒有來源頁）")))
                .andExpect(content().string(containsString("Missing（來源頁抓取失敗：網站回傳錯誤狀態碼）")))
                .andExpect(content().string(containsString("疑似 logo")));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "白貓 蛤").param("lambda", "0.4").param("mu", "0.6").param("rerank", "legacy"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("0.4×K")))
                .andExpect(content().string(containsString("0.6×V")));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "白貓 蛤").param("lambda", "-1"))
                .andExpect(content().string(containsString("λ、μ 必須介於 0 到 10")));
    }

    @Test
    void defaultModeIsConservativeAndModesCanBeSwitched() throws Exception {
        when(html.fetch(org.mockito.ArgumentMatchers.anyString())).thenAnswer(i -> tw.edu.nccu.memedetective.ranking.FetchedPage
                .failure(i.getArgument(0), tw.edu.nccu.memedetective.ranking.FetchStatus.HTTP_ERROR, 403, "HTTP 403"));
        when(mocked.searchImages("白貓 蛤", ImageSearchController.MAX_RESULTS)).thenReturn(new ImageSearchResult("白貓 蛤", List.of(
                new ImageCandidate("https://cdn.test/a.jpg", "", "", "A white cat", 1, 0, "白貓 蛤", ImageCandidate.Origin.TOP_LEVEL),
                new ImageCandidate("https://cdn.test/b.jpg", "", "", "白貓頭上有「蛤」字", 2, 0, "白貓 蛤", ImageCandidate.Origin.TOP_LEVEL)),
                1, 0, 2, 0));
        var mvc = MockMvcBuilders.webAppContextSetup(context).build();
        // 預設：修正版公式，沒有來源頁可驗證的候選維持原始順位（不因單一描述就翻轉）
        mvc.perform(get("/images").param("q", "白貓 蛤"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Java 修正版：Final = P + 0.5 × min(T, V)")))
                .andExpect(content().string(containsString("+ 0.5 × min(T")))
                .andExpect(content().string(containsString("value=\"conservative\" selected")))
                .andExpect(content().string(not(containsString("原 #2 ↑1"))));
        // 舊網址 rerank=true 也導向預設修正版
        mvc.perform(get("/images").param("q", "白貓 蛤").param("rerank", "true"))
                .andExpect(content().string(containsString("Java 修正版：Final")));
        // 舊網址 rerank=legacy 導向組員版 Domain-Aware 重排
        mvc.perform(get("/images").param("q", "白貓 蛤").param("rerank", "legacy"))
                .andExpect(content().string(containsString("Domain-Aware 重排：λ")))
                .andExpect(content().string(containsString("value=\"domain\" selected")));
        mvc.perform(get("/images").param("q", "白貓 蛤").param("rerank", "api"))
                .andExpect(content().string(containsString("<h2>Tavily 原始順位</h2>")))
                .andExpect(content().string(not(containsString("重排結果"))));
    }

    @Test
    void emptyResultsShowHint() throws Exception {
        when(mocked.searchImages("nothing", ImageSearchController.MAX_RESULTS))
                .thenReturn(new ImageSearchResult("nothing", List.of(), 2, 0, 0, 0));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "nothing"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("沒有找到圖片")))
                .andExpect(content().string(not(containsString("related-inline"))));
    }

    @Test
    void imagesInsertInlineRelatedSearchBandsEverySixCardsInBothModes() throws Exception {
        when(html.fetch(org.mockito.ArgumentMatchers.anyString())).thenAnswer(i -> tw.edu.nccu.memedetective.ranking.FetchedPage
                .failure(i.getArgument(0), tw.edu.nccu.memedetective.ranking.FetchStatus.HTTP_ERROR, 403, "403"));
        List<ImageCandidate> twelve = new java.util.ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            twelve.add(new ImageCandidate(
                    "https://cdn" + i + ".test/meme-" + i + ".jpg",
                    "https://site" + i + ".test/post/" + i,
                    "This Is Fine burning room dog comic #" + i,
                    "burning room dog drinking coffee #" + i,
                    i, i, "this is fine", ImageCandidate.Origin.RESULT_PAGE));
        }
        ImageSearchResult res = new ImageSearchResult("this is fine", twelve, 12, 12, 0, 0);
        when(mocked.searchImages("this is fine", ImageSearchController.MAX_RESULTS)).thenReturn(res);
        when(mocked.searchImages("this is fine meme", ImageSearchController.MAX_RESULTS)).thenReturn(res);

        // 重排模式：12 張圖每 6 張下方插入 1 組滿寬相關搜尋列，共 2 組
        String reranked = MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "this is fine").param("memeFirst", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("related-inline-grid")))
                .andExpect(content().string(containsString("burning room")))
                .andReturn().getResponse().getContentAsString();
        int b1 = reranked.indexOf("related-inline-grid");
        int b2 = reranked.indexOf("related-inline-grid", b1 + 1);
        assertTrue(b1 > 0 && b2 > b1, "12 張圖片應於第 6 與第 12 張後各插入一組相關搜尋");

        // 原始順位模式同樣支援每 6 張穿插相關搜尋
        String raw = MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "this is fine").param("rerank", "false").param("memeFirst", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("related-inline-grid")))
                .andReturn().getResponse().getContentAsString();
        int r1 = raw.indexOf("related-inline-grid");
        int r2 = raw.indexOf("related-inline-grid", r1 + 1);
        assertTrue(r1 > 0 && r2 > r1, "API 原始順位模式也應每 6 張插入相關搜尋");
    }

    @Test
    void facebookCandidatesRenderOfficialFacebookEmbedIframe() throws Exception {
        when(html.fetch(org.mockito.ArgumentMatchers.anyString())).thenAnswer(i -> tw.edu.nccu.memedetective.ranking.FetchedPage
                .failure(i.getArgument(0), tw.edu.nccu.memedetective.ranking.FetchStatus.HTTP_ERROR, 403, "403"));
        ImageSearchResult res = new ImageSearchResult("doge meme", List.of(
                new ImageCandidate(
                        "https://lookaside.fbsbx.com/lookaside/crawler/media/?media_id=10161452839471234",
                        "", "", "Facebook meme image", 1, 0, "doge meme", ImageCandidate.Origin.TOP_LEVEL)),
                1, 0, 1, 0);
        when(mocked.searchImages("doge meme", ImageSearchController.MAX_RESULTS)).thenReturn(res);

        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "doge meme").param("memeFirst", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("embed-fb")))
                .andExpect(content().string(containsString("https://www.facebook.com/plugins/post.php?href=")))
                .andExpect(content().string(containsString("開啟 Facebook 原貼文 ↗")));
    }
}
