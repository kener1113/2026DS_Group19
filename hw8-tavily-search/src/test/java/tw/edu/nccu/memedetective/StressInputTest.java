package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

/**
 * 壓力測試：Demo 時同學會亂輸入。每個入口、每種怪輸入都必須回 200 並顯示正常頁面或友善訊息，
 * 不能出現錯誤頁、例外堆疊，也不能把輸入原封不動當 HTML 輸出（XSS）。
 */
@SpringBootTest
class StressInputTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private HtmlHandler html;
    @MockitoBean
    private TavilySearchService search;

    static final List<String> NASTY = List.of(
            "", " ", "\t\n", "a", "?", "%", "%%%", "\\", "'", "\"", "'; DROP TABLE users; --", "1 OR 1=1",
            "<script>alert(1)</script>", "<img src=x onerror=alert(1)>", "{{7*7}}", "${7*7}", "[[${7*7}]]", "__${T(java.lang.Runtime)}__::x",
            "😂😂😂", "🐱 meme", "👨‍👩‍👧‍👦", "​​", "\u0000", "﻿cat", "ﾈｺ", "ＡＢＣ", "Ⓜ️",
            "猫 ミーム", "고양이 밈", "кошка мем", "قطة ميم", "חתול", "गाय", "แมว", "mèmé çà", "ß", "İstanbul",
            "a".repeat(300), "a".repeat(301), "貓".repeat(300), "word ".repeat(80), "a:b:c", "cat:-1", "cat:abc", "cat:NaN",
            "cat:Infinity", ":2", "::", ",,,", "、、、", "the a is of", "(((", "[a-z]+", ".*", "\\d+", "$1", "http://", "https://localhost/",
            "file:///etc/passwd", "javascript:alert(1)", "../../etc/passwd", "%00", "%E8%9B%A4", "+", "&q=x", "#", "q=1&rerank=false");

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context).build();
    }

    private void stubNetwork() {
        when(search.search(anyString())).thenAnswer(inv -> List.of(
                new TavilySearchService.Result("<b>T</b>", "https://a.test/p", "<script>x</script>"),
                new TavilySearchService.Result("U", "https://b.test/q", "")));
        when(search.searchImages(anyString(), anyInt())).thenAnswer(inv -> new ImageSearchResult(inv.getArgument(0),
                List.of(new ImageCandidate("https://a.test/i.jpg", "https://a.test/p", "T", "desc <b>", 1, 1, inv.getArgument(0),
                        ImageCandidate.Origin.RESULT_PAGE)), 1, 1, 0, 0));
        when(html.fetch(anyString())).thenAnswer(inv -> new FetchedPage(inv.getArgument(0), inv.getArgument(0), FetchStatus.OK, 200,
                "page", "cat meme 貓 ミーム 고양이 😂 <script>", "", List.of()));
        when(html.fetchRobotsTxt(any(URI.class))).thenReturn(null);
    }

    private static void assertFriendly(String what, MockHttpServletResponse r) throws Exception {
        assertFriendly(what, r, 200);
    }

    private static void assertFriendly(String what, MockHttpServletResponse r, int status) throws Exception {
        String body = r.getContentAsString();
        assertEquals(status, r.getStatus(), what + " → HTTP " + r.getStatus());
        assertFalse(body.contains("Whitelabel") || body.contains("Exception") || body.contains("at tw.edu"), what + " 顯示錯誤頁");
        assertFalse(body.contains("<script>alert(1)</script>") || body.contains("<img src=x onerror"), what + " 沒有跳脫 HTML");
        assertFalse(body.contains(">49<"), what + " 樣板注入被執行");
    }

    @Test
    void everyEndpointSurvivesNastyQueries() throws Exception {
        stubNetwork();
        MockMvc mvc = mvc();
        for (String q : NASTY) {
            for (String path : List.of("/", "/pages", "/sites", "/images")) {
                assertFriendly(path + "?q=" + q, mvc.perform(get(path).param("q", q)).andReturn().getResponse());
            }
            assertFriendly("/pages keywords=" + q, mvc.perform(get("/pages").param("urls", "https://a.test/").param("keywords", q)).andReturn().getResponse());
            assertFriendly("/sites keywords=" + q, mvc.perform(get("/sites").param("urls", "https://a.test/").param("keywords", q)).andReturn().getResponse());
            assertFriendly("/pages urls=" + q, mvc.perform(get("/pages").param("urls", q).param("keywords", "cat")).andReturn().getResponse());
            assertFriendly("/sites urls=" + q, mvc.perform(get("/sites").param("urls", q).param("keywords", "cat")).andReturn().getResponse());
        }
    }

    @Test
    void badParameterTypesAreFriendly() throws Exception {
        stubNetwork();
        MockMvc mvc = mvc();
        String[][] cases = {{"lambda", "abc"}, {"lambda", "1e999"}, {"lambda", "-1"}, {"mu", "NaN"}, {"rerank", "maybe"}, {"lambda", ""}};
        for (String[] c : cases) {
            assertFriendly("/images " + c[0] + "=" + c[1], mvc.perform(get("/images").param("q", "cat").param(c[0], c[1])).andReturn().getResponse());
        }
        MockHttpServletResponse missing = mvc.perform(get("/no-such-page")).andReturn().getResponse();
        assertFriendly("/no-such-page", missing, 404);
        assertTrue(missing.getContentAsString().contains("找不到這個頁面"));

    }

    @Test
    void searchServiceFailuresAreFriendly() throws Exception {
        when(search.search(anyString())).thenThrow(new TavilySearchService.SearchException("搜尋連線逾時或回應異常，請檢查網路後重試。"));
        when(search.searchImages(anyString(), anyInt())).thenThrow(new TavilySearchService.SearchException("搜尋次數或額度已達限制，請稍後重試或檢查 Tavily 額度。"));
        MockMvc mvc = mvc();
        for (String path : List.of("/", "/pages", "/sites", "/images")) {
            MockHttpServletResponse r = mvc.perform(get(path).param("q", "cat")).andReturn().getResponse();
            assertFriendly(path, r);
            assertTrue(r.getContentAsString().contains("請稍後重試") || r.getContentAsString().contains("請檢查網路"), path);
        }
    }

    @Test
    void unexpectedRuntimeErrorsStillShowAFriendlyPage() throws Exception {
        when(search.search(anyString())).thenThrow(new IllegalStateException("boom"));
        when(search.searchImages(anyString(), anyInt())).thenThrow(new NullPointerException());
        MockMvc mvc = mvc();
        for (String path : List.of("/", "/pages", "/sites", "/images")) {
            MockHttpServletResponse r = mvc.perform(get(path).param("q", "cat")).andReturn().getResponse();
            assertFriendly(path, r, 500);
            assertTrue(r.getContentAsString().contains("請換個關鍵字或稍後再試"), path);
            assertFalse(r.getContentAsString().contains("boom"), "不能露出例外訊息");
        }
    }

    @Test
    void emptyResultsAreFriendly() throws Exception {
        when(search.search(anyString())).thenReturn(List.of());
        when(search.searchImages(anyString(), anyInt())).thenAnswer(inv -> new ImageSearchResult(inv.getArgument(0), List.of(), 0, 0, 0, 0));
        MockMvc mvc = mvc();
        for (String path : List.of("/", "/pages", "/sites", "/images")) {
            assertFriendly(path, mvc.perform(get(path).param("q", "zxqv不存在的梗")).andReturn().getResponse());
        }
    }

    @Test
    void manyConcurrentRequests() throws Exception {
        stubNetwork();
        MockMvc mvc = mvc();
        ExecutorService pool = Executors.newFixedThreadPool(16);
        try {
            List<Future<MockHttpServletResponse>> fs = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                String path = List.of("/", "/pages", "/sites", "/images").get(i % 4);
                String q = NASTY.get(i % NASTY.size()) + " " + i;
                fs.add(pool.submit(() -> mvc.perform(get(path).param("q", q)).andReturn().getResponse()));
            }
            for (int i = 0; i < fs.size(); i++) assertFriendly("concurrent #" + i, fs.get(i).get());
        } finally {
            pool.shutdownNow();
        }
    }
}
