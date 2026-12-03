package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

@SpringBootTest
class SiteRankingPageTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private HtmlHandler html;
    @MockitoBean
    private TavilySearchService search;

    @Test
    void showsSiteRankingTreeAndNotes() throws Exception {
        when(html.fetchRobotsTxt(any(URI.class))).thenReturn("User-agent: *\nDisallow: /secret\n");
        when(html.fetch(anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            return switch (u) {
                case "https://s.test/" -> new FetchedPage(u, u, FetchStatus.OK, 200, "Home", "cat meme", "",
                        List.of("https://s.test/a", "https://s.test/secret"));
                case "https://s.test/a" -> new FetchedPage(u, u, FetchStatus.OK, 200, "Child A", "cat cat", "", List.of());
                default -> FetchedPage.failure(u, FetchStatus.HTTP_ERROR, 503, "HTTP 503");
            };
        });
        MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/sites").param("urls", "https://s.test/\nhttps://down.test/").param("keywords", "cat:2, meme"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Child A")))
                .andExpect(content().string(containsString("5.00")))   // 3 + 0.5 × 4
                .andExpect(content().string(containsString("robots.txt 不允許抓取")))
                .andExpect(content().string(containsString("已讀取並遵守 robots.txt")))
                .andExpect(content().string(containsString("Missing")))
                .andExpect(content().string(containsString("2 / 3")))
                .andExpect(content().string(containsString("0 / 1")));
    }

    @Test
    void stage3ReranksSearchEngineSitesAndShowsOriginalRank() throws Exception {
        when(search.search("cat meme")).thenReturn(List.of(
                new TavilySearchService.Result("Weak", "https://weak.test/", ""),
                new TavilySearchService.Result("Weak again", "https://weak.test/other", ""),
                new TavilySearchService.Result("Strong", "https://strong.test/", "")));
        when(html.fetchRobotsTxt(any(URI.class))).thenReturn("");
        when(html.fetch(anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            return switch (u) {
                case "https://weak.test/" -> new FetchedPage(u, u, FetchStatus.OK, 200, "Weak site", "meme", "", List.of());
                case "https://strong.test/" -> new FetchedPage(u, u, FetchStatus.OK, 200, "Strong site", "cat cat meme meme", "", List.of());
                default -> FetchedPage.failure(u, FetchStatus.HTTP_ERROR, 404, "HTTP 404");
            };
        });
        String body = MockMvcBuilders.webAppContextSetup(context).build()
                .perform(get("/sites").param("q", "cat meme"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("搜尋引擎名次")))
                .andExpect(content().string(containsString("#3")))      // strong.test 原本是第 3 筆
                .andExpect(content().string(containsString("↑ 1")))
                .andExpect(content().string(containsString("同網站已列入")))
                .andExpect(content().string(containsString("Stage 4 · 相關關鍵字")))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(body.indexOf("strong.test", body.indexOf("<tbody>")) < body.indexOf("weak.test", body.indexOf("<tbody>")), "strong.test 應排在前面");
    }

    @Test
    void pickSitesKeepsFirstResultPerHostAndCapsCount() {
        List<TavilySearchService.Result> rs = new java.util.ArrayList<>();
        for (int i = 1; i <= 7; i++) rs.add(new TavilySearchService.Result("t", "https://h" + i + ".test/p", ""));
        rs.add(1, new TavilySearchService.Result("dup", "https://h1.test/q", ""));
        SiteRankingController.Pick p = SiteRankingController.pickSites(rs, 5);
        org.junit.jupiter.api.Assertions.assertEquals(5, p.urls().size());
        org.junit.jupiter.api.Assertions.assertEquals(3, p.apiRanks().get("https://h2.test/p"));
        org.junit.jupiter.api.Assertions.assertEquals(3, p.skipped().size());
    }
}
