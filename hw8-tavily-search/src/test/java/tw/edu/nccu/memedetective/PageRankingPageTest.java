package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

@SpringBootTest
class PageRankingPageTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private HtmlHandler html;
    @MockitoBean
    private TavilySearchService search;

    private MockMvc mvc() { return MockMvcBuilders.webAppContextSetup(context).build(); }

    @Test
    void manualUrlsShowCountsScoresRanksAndFailures() throws Exception {
        when(html.fetch("https://a.test/")).thenReturn(new FetchedPage("https://a.test/", "https://a.test/", FetchStatus.OK, 200,
                "Page A", "cat cat woman meme meme meme", ""));
        when(html.fetch("https://b.test/")).thenReturn(FetchedPage.failure("https://b.test/", FetchStatus.HTTP_ERROR, 403, "HTTP 403"));

        mvc().perform(get("/pages").param("urls", "https://b.test/\nhttps://a.test/").param("keywords", "cat:2, woman:2, meme"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Page A")))
                .andExpect(content().string(containsString("2 → 4.0")))
                .andExpect(content().string(containsString("9.00")))
                .andExpect(content().string(containsString("抓取失敗：網站回傳錯誤狀態碼（HTTP 403）")))
                .andExpect(content().string(containsString("成功 1/2 頁")));
        verify(search, never()).search(ArgumentMatchers.anyString());
    }

    @Test
    void queryOnlyUsesTavilyUrlsAndQueryWordsAsKeywords() throws Exception {
        when(search.search("this is fine")).thenReturn(List.of(new TavilySearchService.Result("t", "https://c.test/", "s")));
        when(html.fetch("https://c.test/")).thenReturn(new FetchedPage("https://c.test/", "https://c.test/", FetchStatus.OK, 200,
                "Fine", "this is fine fine", ""));
        mvc().perform(get("/pages").param("q", "this is fine"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Tavily 搜尋「this is fine」")))
                .andExpect(content().string(containsString("fine ×1.0")))
                .andExpect(content().string(not(containsString("this ×1.0"))))
                .andExpect(content().string(containsString("2.00")));
    }

    @Test
    void queryKeywordsDropEnglishStopwordsButNotWhenNothingIsLeft() {
        org.junit.jupiter.api.Assertions.assertEquals(List.of("fine", "meme"), PageRankingController.keywordsFromQuery("this is fine meme"));
        org.junit.jupiter.api.Assertions.assertEquals(List.of("白貓", "蛤"), PageRankingController.keywordsFromQuery("白貓 蛤"));
        org.junit.jupiter.api.Assertions.assertEquals(List.of("To", "be"), PageRankingController.keywordsFromQuery("To be"));
    }

    @Test
    void emptyFormAndBadKeywordsAreFriendly() throws Exception {
        mvc().perform(get("/pages")).andExpect(status().isOk()).andExpect(content().string(not(containsString("Page Ranking 結果"))));
        mvc().perform(get("/pages").param("urls", "https://a.test/").param("keywords", "cat:abc"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("無法讀取權重")));
    }
}
