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

    static final String JSON = """
            {"images":[{"url":"https://cdn.test/top.jpg","description":"no source"}],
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

        assertEquals(List.of("https://i.kym.test/fine.jpg", "https://i.imgflip.test/fine.jpg", "https://i.kym.test/fine.jpg"),
                r.candidates().stream().map(ImageCandidate::imageUrl).toList());
        assertEquals(List.of("https://kym.test/this-is-fine", "https://imgflip.test/fine", "https://imgflip.test/fine"),
                r.candidates().stream().map(ImageCandidate::sourcePageUrl).toList());
        assertEquals(List.of(1, 2, 3), r.candidates().stream().map(ImageCandidate::apiRank).toList());
        assertEquals(List.of(1, 3, 3), r.candidates().stream().map(ImageCandidate::resultRank).toList());
        assertEquals("A dog in a burning room", r.candidates().get(0).apiDescription());
        assertEquals("", r.candidates().get(1).apiDescription()); // 字串格式沒有描述
        assertEquals(3, r.resultCount());
        assertEquals(2, r.resultsWithImages());
        assertEquals(1, r.topLevelImagesWithoutSource());
        assertEquals(1, r.skippedUnsafeUrls());

        var req = ArgumentCaptor.forClass(HttpRequest.class);
        verify(c).send(req.capture(), any(HttpResponse.BodyHandler.class));
        String body = bodyOf(req.getValue());
        assertTrue(body.contains("\"include_images\":true"), body);
        assertTrue(body.contains("\"include_image_descriptions\":true"), body);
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
    void pageShowsImagesSourcesAndHonestCounts() throws Exception {
        when(mocked.searchImages("this is fine", ImageSearchController.MAX_RESULTS)).thenReturn(new ImageSearchResult("this is fine",
                List.of(new ImageCandidate("https://i.kym.test/fine.jpg", "https://kym.test/this-is-fine", "This Is Fine | KYM",
                        "A dog <b>in</b> fire", 1, 1, "this is fine")), 3, 1, 4, 0));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "this is fine"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("src=\"https://i.kym.test/fine.jpg\"")))
                .andExpect(content().string(containsString("href=\"https://kym.test/this-is-fine\"")))
                .andExpect(content().string(containsString("1/3 筆結果有附圖")))
                .andExpect(content().string(containsString("另有 4 張無來源頁的圖片未採用")))
                .andExpect(content().string(containsString("Tavily 描述（非網頁原文）")))
                .andExpect(content().string(not(containsString("<b>in</b>"))));
    }

    @Test
    void emptyResultsShowHint() throws Exception {
        when(mocked.searchImages("nothing", ImageSearchController.MAX_RESULTS))
                .thenReturn(new ImageSearchResult("nothing", List.of(), 2, 0, 0, 0));
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/images").param("q", "nothing"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("沒有可對應來源頁的圖片")));
    }
}
