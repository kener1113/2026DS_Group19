package tw.edu.nccu.memedetective.eval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tw.edu.nccu.memedetective.TavilySearchService;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

class EvaluationRunnerTest {
    private static final String PAGE_URL = "https://memes.test/post/huh-cat";
    private static final String TARGET = "https://memes.test/img/huh-cat-rainbow.jpg";
    private static final String TAVILY = """
            {"images": [
              {"url": "https://memes.test/img/logo.png", "description": "site logo"},
              {"url": "https://memes.test/img/white-cat.jpg", "description": "a white cat sitting on a rug"},
              {"url": "%s", "description": "白貓 在 七彩 背景 前 頭上 有 蛤 字"}
            ],
            "results": [
              {"url": "%s", "title": "蛤貓 梗圖", "images": [{"url": "%s", "description": ""}]}
            ]}
            """.formatted(TARGET, PAGE_URL, TARGET);
    private static final String HTML = """
            <html><head><title>白貓 蛤 梗圖</title></head><body>
            <figure><img src="/img/huh-cat-rainbow.jpg" alt="白貓 蛤 七彩背景"><figcaption>蛤貓梗圖</figcaption></figure>
            </body></html>""";

    private static EvalStore storeWithCase(Path dir) throws Exception {
        Files.writeString(dir.resolve("cases.json"), """
                [{"id": "c01", "query": "白貓 蛤 七彩背景 梗圖", "target": "原版蛤貓"}]""");
        return new EvalStore(dir);
    }

    @Test
    void captureSavesTavilyAndPagesThenReplaysOffline(@TempDir Path dir) throws Exception {
        EvalStore store = storeWithCase(dir);
        JsonNode json = new ObjectMapper().readTree(TAVILY);
        TavilySearchService tavily = mock(TavilySearchService.class);
        when(tavily.imageSearchJson(anyString(), anyInt())).thenReturn(json);
        HtmlHandler html = mock(HtmlHandler.class);
        HtmlHandler.PageWithHtml fetched = new HtmlHandler.PageWithHtml(HtmlHandler.fromHtml(PAGE_URL, PAGE_URL, 200, HTML), HTML);
        when(html.fetchWithHtml(PAGE_URL)).thenReturn(fetched);

        EvaluationRunner runner = new EvaluationRunner(store);
        List<String> log = runner.capture(tavily, html, false);
        assertTrue(log.get(0).contains("來源頁 1/1 成功"), log.toString());
        assertTrue(store.hasTavily("c01"));

        Map<String, FetchedPage> pages = store.loadPages("c01");
        assertEquals(FetchStatus.OK, pages.get(PAGE_URL).status());
        assertEquals("白貓 蛤 梗圖", pages.get(PAGE_URL).title());
        assertEquals(1, pages.get(PAGE_URL).images().size());

        // 第二次 capture 不會再呼叫 API
        TavilySearchService tavily2 = mock(TavilySearchService.class);
        assertTrue(runner.capture(tavily2, html, false).get(0).contains("略過"));
        verify(tavily2, never()).imageSearchJson(anyString(), anyInt());
    }

    @Test
    void failedPagesAreReplayedAsFailures(@TempDir Path dir) throws Exception {
        EvalStore store = storeWithCase(dir);
        FetchedPage failed = FetchedPage.failure(PAGE_URL, FetchStatus.HTTP_ERROR, 403, "HTTP 403");
        store.savePages("c01", Map.of(PAGE_URL, new HtmlHandler.PageWithHtml(failed, null)));
        FetchedPage back = store.loadPages("c01").get(PAGE_URL);
        assertEquals(FetchStatus.HTTP_ERROR, back.status());
        assertEquals(403, back.httpStatus());
        assertEquals(FetchStatus.NETWORK_ERROR, new ReplayHtmlHandler(Map.of()).fetch("https://other.test/").status());
    }

    @Test
    void evaluateComparesApiOrderWithReranking(@TempDir Path dir) throws Exception {
        EvalStore store = storeWithCase(dir);
        store.saveTavily("c01", new ObjectMapper().readTree(TAVILY));
        store.savePages("c01", Map.of(PAGE_URL,
                new HtmlHandler.PageWithHtml(HtmlHandler.fromHtml(PAGE_URL, PAGE_URL, 200, HTML), HTML)));
        Files.writeString(dir.resolve("labels.json"), """
                {"c01": {"%s": "EXACT", "https://memes.test/img/white-cat.jpg": "TEMPLATE", "https://memes.test/img/logo.png": "NO"}}""".formatted(TARGET));

        EvaluationRunner runner = new EvaluationRunner(store);
        assertTrue(runner.sheets().get(0).contains("標記檔條目 3 張"));
        assertTrue(Files.readString(dir.resolve("replay/c01/labeling.html")).contains("EXACT"));

        String md = runner.evaluate();
        assertTrue(Files.exists(dir.resolve("results.csv")));
        // 原始順位：目標在第 3 名；預設重排把它拉到第 1 名
        String csv = Files.readString(dir.resolve("results.csv"));
        assertTrue(csv.contains("\"API 原始順位\",3,2"), csv);
        assertTrue(csv.contains("\"重排 λ=0.4 μ=0.6（預設）\",1,1"), csv);
        assertTrue(md.contains("| 重排 λ=0.4 μ=0.6（預設） | 1/1 | 1.00 | 1.00 | 1.00 | 1.000 | 1.00 | 1／0／0 |"), md);
    }

    @Test
    void unlabeledCasesAreReportedNotCounted(@TempDir Path dir) throws Exception {
        EvalStore store = storeWithCase(dir);
        String md = new EvaluationRunner(store).evaluate();
        assertTrue(md.contains("c01（沒有存檔）"), md);
        assertTrue(md.contains("0 個已標記案例"), md);
    }
}
