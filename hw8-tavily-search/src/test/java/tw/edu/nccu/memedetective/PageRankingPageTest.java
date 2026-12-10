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
    void stage4DerivesRelatedTermsFromTopPages() throws Exception {
        List<TavilySearchService.Result> rs = List.of(
                new TavilySearchService.Result("1", "https://p1.test/", ""), new TavilySearchService.Result("2", "https://p2.test/", ""),
                new TavilySearchService.Result("3", "https://p3.test/", ""), new TavilySearchService.Result("4", "https://p4.test/", ""));
        when(search.search("this is fine")).thenReturn(rs);
        when(html.fetch(ArgumentMatchers.anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            String text = switch (u) {
                case "https://p1.test/" -> "fine fine fine dog burning room kc green";
                case "https://p2.test/" -> "fine fine dog burning room gunshow";
                case "https://p3.test/" -> "fine burning room kc green";
                default -> "fine weather today";
            };
            return new FetchedPage(u, u, FetchStatus.OK, 200, u, text, "");
        });
        mvc().perform(get("/pages").param("q", "this is fine"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Stage 4 · 相關關鍵字")))
                .andExpect(content().string(containsString("burning room")))
                .andExpect(content().string(containsString("q=this%20is%20fine%20burning%20room")))
                .andExpect(content().string(containsString("加入前 2 個相關詞再搜一次")))
                .andExpect(content().string(not(containsString(">weather<"))));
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

    @Test
    void unsafeManualUrlIsNotRenderedAsLinkAndQueryModeKeepsFormClean() throws Exception {
        when(html.fetch("javascript:alert(1)")).thenReturn(FetchedPage.failure("javascript:alert(1)", FetchStatus.INVALID_URL, 0, "只接受 http/https 網址"));
        mvc().perform(get("/pages").param("urls", "javascript:alert(1)").param("keywords", "cat"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("href=\"javascript:alert(1)\""))));

        when(search.search("doge meme")).thenReturn(List.of(new TavilySearchService.Result("Doge", "https://d.test/", "s")));
        when(html.fetch("https://d.test/")).thenReturn(new FetchedPage("https://d.test/", "https://d.test/", FetchStatus.OK, 200, "Doge", "doge meme", ""));
        String body = mvc().perform(get("/pages").param("q", "doge meme"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertFalse(body.contains("value=\"doge:1"), "自動拆詞不應回填 keywords 欄");
        org.junit.jupiter.api.Assertions.assertTrue(body.contains("></textarea>"), "q 模式不應把抓到的網址塞進 urls 框");
    }

    @Test
    void memeFirstPenalizesDictionaryPageAndSingleWordSpam() throws Exception {
        when(search.search("血流成河 梗圖")).thenReturn(List.of(
                new TavilySearchService.Result("血流成河 - 教育部成語典", "https://dict.idioms.moe.edu.tw/idiom", ""),
                new TavilySearchService.Result("血流成河 梗圖", "https://memes.tw/wtf/1", "")));
        when(html.fetch("https://dict.idioms.moe.edu.tw/idiom")).thenReturn(new FetchedPage(
                "https://dict.idioms.moe.edu.tw/idiom", "https://dict.idioms.moe.edu.tw/idiom", FetchStatus.OK, 200,
                "血流成河 - 教育部成語典", "血流成河 ".repeat(20), ""));
        when(html.fetch("https://memes.tw/wtf/1")).thenReturn(new FetchedPage(
                "https://memes.tw/wtf/1", "https://memes.tw/wtf/1", FetchStatus.OK, 200,
                "血流成河 梗圖", "血流成河 血流成河 血流成河 血流成河 梗圖 梗圖", ""));

        String body = mvc().perform(get("/pages").param("q", "血流成河 梗圖"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("字典／百科網站")))
                .andReturn().getResponse().getContentAsString();
        int tbody = body.indexOf("<tbody>");
        org.junit.jupiter.api.Assertions.assertTrue(body.indexOf("memes.tw", tbody) < body.indexOf("moe.edu.tw", tbody),
                "梗圖網站應排在成語典前面");
    }

    @Test
    void pagesInsertsInlineRelatedRowAfterFourthPage() throws Exception {
        List<TavilySearchService.Result> five = List.of(
                new TavilySearchService.Result("1", "https://p1.test/", ""),
                new TavilySearchService.Result("2", "https://p2.test/", ""),
                new TavilySearchService.Result("3", "https://p3.test/", ""),
                new TavilySearchService.Result("4", "https://p4.test/", ""),
                new TavilySearchService.Result("5", "https://p5.test/", ""));
        when(search.search("this is fine")).thenReturn(five);
        when(html.fetch(ArgumentMatchers.anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            String text = switch (u) {
                case "https://p1.test/" -> "fine fine fine dog burning room kc green";
                case "https://p2.test/" -> "fine fine dog burning room gunshow";
                case "https://p3.test/" -> "fine burning room kc green";
                case "https://p4.test/" -> "fine weather report";
                default -> "fine random footer";
            };
            return new FetchedPage(u, u, FetchStatus.OK, 200, u, text, "");
        });
        String body = mvc().perform(get("/pages").param("q", "this is fine").param("memeFirst", "false"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("related-inline-row")))
                .andReturn().getResponse().getContentAsString();
        int tbody = body.indexOf("<tbody>");
        int inlineRow = body.indexOf("related-inline-row", tbody);
        org.junit.jupiter.api.Assertions.assertTrue(inlineRow > body.indexOf("p4.test", tbody)
                && inlineRow < body.indexOf("p5.test", tbody), "5 筆網頁結果時應在第 4 與第 5 筆之間插入內嵌相關搜尋列");
    }
}
