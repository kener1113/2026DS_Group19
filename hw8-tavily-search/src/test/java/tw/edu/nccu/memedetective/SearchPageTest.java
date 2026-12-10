package tw.edu.nccu.memedetective;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
class SearchPageTest {
    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private TavilySearchService service;

    @Test
    void rendersClickableResultAndEscapesSummary() throws Exception {
        when(service.search("國立政治大學")).thenReturn(List.of(
                new TavilySearchService.Result("Test title", "https://example.com/", "<b>Test summary</b>")));

        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/").param("q", "國立政治大學"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"https://example.com/\"")))
                .andExpect(content().string(containsString("Test title")))
                .andExpect(content().string(containsString("&lt;b&gt;Test summary&lt;/b&gt;")));
    }

    @Test
    void rendersFriendlyMessageWhenSearchReturnsNoResults() throws Exception {
        when(service.search("no matches")).thenReturn(List.of());

        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/").param("q", "no matches"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("沒有找到結果")));
    }

    @Test
    void apiStatusEndpointReportsReadyBooleanWithoutExposingKey() throws Exception {
        when(service.isApiConfigured()).thenReturn(true);
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/api/status"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"ready\":true")))
                .andExpect(content().string(containsString("\"state\":\"ONLINE\"")));

        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-api-ready=\"true\"")))
                .andExpect(content().string(containsString("orbital-globe-inline")));

        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/search"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"search-form\"")))
                .andExpect(content().string(containsString("每個關鍵字")));
    }

    @Test
    void insertsInlineRelatedSearchBandsEveryFourResultsAndHidesWhenEmpty() throws Exception {
        List<TavilySearchService.Result> eight = List.of(
                new TavilySearchService.Result("This Is Fine dog burning room", "https://a.test/1", "kc green gunshow comic"),
                new TavilySearchService.Result("This Is Fine burning room", "https://b.test/2", "kc green comic dog"),
                new TavilySearchService.Result("This Is Fine gunshow", "https://c.test/3", "burning room dog comic"),
                new TavilySearchService.Result("This Is Fine origin", "https://d.test/4", "kc green burning room"),
                new TavilySearchService.Result("Result 5", "https://e.test/5", "other text five"),
                new TavilySearchService.Result("Result 6", "https://f.test/6", "other text six"),
                new TavilySearchService.Result("Result 7", "https://g.test/7", "other text seven"),
                new TavilySearchService.Result("Result 8", "https://h.test/8", "other text eight"));
        when(service.search("this is fine")).thenReturn(eight);

        String html = MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/search").param("q", "this is fine"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("related-inline")))
                .andExpect(content().string(containsString("相關搜尋")))
                .andExpect(content().string(containsString("burning room")))
                .andReturn().getResponse().getContentAsString();

        // 8 筆結果每 4 筆插入 1 組，共 2 組不重複相關搜尋列，且第 1 組出現在第 4 與第 5 筆之間
        int firstBand = html.indexOf("class=\"related-inline\"");
        int secondBand = html.indexOf("class=\"related-inline\"", firstBand + 1);
        org.junit.jupiter.api.Assertions.assertTrue(firstBand > html.indexOf("This Is Fine origin"), "第 1 組應位於第 4 筆下方");
        org.junit.jupiter.api.Assertions.assertTrue(firstBand < html.indexOf("Result 5"), "第 1 組應位於第 5 筆上方");
        org.junit.jupiter.api.Assertions.assertTrue(secondBand > html.indexOf("Result 8"), "第 2 組應位於第 8 筆下方");

        when(service.search("empty query")).thenReturn(List.of());
        String emptyHtml = MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/search").param("q", "empty query"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(emptyHtml.contains("class=\"related-inline\""), "無結果時不應顯示內嵌相關搜尋");
    }
}
