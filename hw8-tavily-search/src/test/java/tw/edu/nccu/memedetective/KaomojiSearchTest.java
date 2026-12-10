package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import tw.edu.nccu.memedetective.image.*;
import tw.edu.nccu.memedetective.ranking.*;

@SpringBootTest
class KaomojiSearchTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private TavilySearchService mockedTavily;
    @MockitoBean
    private HtmlHandler mockedHtml;

    @Test
    void kaomojiCatalogTranslatesCuratedWesternMixedAndUnlistedKaomoji() {
        // 經典日式顏文字（含經 NFKC 正規化後的翻桌、攤手、壞笑、貓、熊、抱抱、撒花）
        assertEquals("table flip angry", QueryTerms.toSearchQuery("(╯°□°）╯︵ ┻━┻"));
        assertEquals("table flip angry", QueryTerms.toSearchQuery(QueryText.clean("(╯°□°）╯︵ ┻━┻")));
        assertEquals("shrug idk", QueryTerms.toSearchQuery("¯\\_(ツ)_/¯"));
        assertEquals("shrug idk", QueryTerms.toSearchQuery(QueryText.clean("¯\\_(ツ)_/¯")));
        assertEquals("lenny face smirk", QueryTerms.toSearchQuery("( ͡° ͜ʖ ͡°)"));
        assertEquals("disapproval stare", QueryTerms.toSearchQuery("ಠ_ಠ"));
        assertEquals("cat", QueryTerms.toSearchQuery("ฅ^•ﻌ•^ฅ"));
        assertEquals("bear", QueryTerms.toSearchQuery("ʕ•ᴥ•ʔ"));
        assertEquals("hug love", QueryTerms.toSearchQuery("(づ｡◕‿‿◕｡)づ"));
        // 含 ✿ / ♥ 的顏文字應完整歸類為顏文字，不被 EmojiCatalog 拆碎
        var happy = QueryTerms.translateSymbols("ヽ(✿ﾟ▽ﾟ)ノ");
        assertTrue(happy.hasKaomoji());
        assertFalse(happy.hasEmoji());
        assertEquals("happy celebration", happy.searchQuery());
        assertEquals("顏文字語意轉譯", happy.hintLabel());

        // 西式與網路常見表情詞
        assertEquals("crying sad", QueryTerms.toSearchQuery("QAQ"));
        assertEquals("orz defeated", QueryTerms.toSearchQuery("orz"));
        assertEquals("laughing xd", QueryTerms.toSearchQuery("XD"));
        assertEquals("uwu cute", QueryTerms.toSearchQuery("uwu"));
        assertEquals("cat cute", QueryTerms.toSearchQuery(":3"));
        assertEquals("heart love", QueryTerms.toSearchQuery("<3"));
        assertEquals("speechless deadpan", QueryTerms.toSearchQuery("= ="));

        // 中文語境混搭與顏文字＋Emoji 混搭
        assertEquals("白貓 哭", QueryTerms.toSearchQuery("白貓 (T_T)"));
        assertEquals("白貓 翻桌", QueryTerms.toSearchQuery("白貓 (╯°□°）╯︵ ┻━┻"));
        var mixed = QueryTerms.translateSymbols("(T_T) 🐱");
        assertTrue(mixed.hasKaomoji());
        assertTrue(mixed.hasEmoji());
        assertEquals("crying sad cat", mixed.searchQuery());
        assertEquals("表情符號／顏文字語意轉譯", mixed.hintLabel());

        // 純顏文字內含 益／一 字元時，不得誤判為中文語境
        assertEquals("angry rage", QueryTerms.toSearchQuery("(╬ಠ益ಠ)"));

        // 未收錄變體顏文字自動結構推導情緒
        assertTrue(KaomojiCatalog.hasKaomoji("(╯‵▽′)╯︵ ┻━┻"));
        assertEquals("table flip angry", QueryTerms.toSearchQuery("(╯‵▽′)╯︵ ┻━┻"));
        assertEquals("crying sad", QueryTerms.toSearchQuery("(；´д`;)"));

        // 梗圖補強查詢自動接軌顏文字語意
        assertEquals("table flip angry meme", SitePolicy.memeQueryFor("(╯°□°）╯︵ ┻━┻"));
        assertEquals("白貓 哭 梗圖", SitePolicy.memeQueryFor("白貓 QAQ"));
    }

    @Test
    void normalTextUrlsCodeAndNastyInputsNeverFalsePositiveAsKaomoji() {
        List<String> nonKaomoji = List.of(
                "cat meme", "Re:Zero", "10:30", "http://example.com", "https://localhost/test",
                "a:b:c", "cat:-1", "cat:2", "(((", "[a-z]+", "1 OR 1=1", "q=1&rerank=false",
                "java == equals", "(cat)", "(meme template)", "(白貓梗圖)", "(2026)",
                "<script>alert(1)</script>", "{{7*7}}", "${7*7}", "file:///etc/passwd");
        for (String s : nonKaomoji) {
            assertFalse(KaomojiCatalog.hasKaomoji(s), "不應誤判為顏文字：" + s);
            assertEquals(s, QueryTerms.toSearchQuery(s), "非顏文字查詢不應被改寫：" + s);
        }
    }

    @Test
    void queryTermsQueryExpanderAndImageRankerWorkWithKaomoji() {
        assertEquals(List.of("table", "flip", "angry"), QueryTerms.keywordsFromQuery("(╯°□°）╯︵ ┻━┻"));
        assertEquals(List.of("白貓", "哭"), QueryTerms.keywordsFromQuery("白貓 (T_T)"));

        List<QueryTerm> terms = QueryExpander.expand("¯\\_(ツ)_/¯");
        assertEquals(1, terms.size());
        assertTrue(terms.get(0).variants().contains("shrug"));
        assertTrue(terms.get(0).variants().contains("攤手"));

        HtmlHandler offline = org.mockito.Mockito.mock(HtmlHandler.class);
        when(offline.fetch(anyString())).thenAnswer(i -> FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "403"));
        ImageSearchResult res = new ImageSearchResult("(╯°□°）╯︵ ┻━┻", List.of(
                new ImageCandidate("https://blog.test/sunny.jpg", "https://blog.test/a", "Sunny park", "a quiet garden", 1, 1, "(╯°□°）╯︵ ┻━┻", ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://i.imgflip.com/table-flip-angry-meme.jpg", "https://imgflip.com/m/table-flip", "Table Flip Angry Meme", "angry cartoon character flipping a table meme", 2, 2, "(╯°□°）╯︵ ┻━┻", ImageCandidate.Origin.RESULT_PAGE)
        ), 2, 2, 0, 0);
        ImageRanking ranking = new ImageRanker(offline).rank(res, 1.0, 1.0);
        assertEquals("https://i.imgflip.com/table-flip-angry-meme.jpg", ranking.images().get(0).candidate().imageUrl());
    }

    @Test
    void allFourEndpointsSupportKaomojiSearchAndShowFriendlyNotice() throws Exception {
        when(mockedTavily.search("shrug idk")).thenReturn(List.of(
                new TavilySearchService.Result("Shrug Meme", "https://memes.test/shrug", "shrug idk meme")));
        when(mockedTavily.search("table flip angry meme")).thenReturn(List.of(
                new TavilySearchService.Result("Table Flip Meme", "https://memes.test/flip", "table flip angry")));
        when(mockedTavily.search(anyString(), anyInt(), anyList())).thenReturn(List.of(
                new TavilySearchService.Result("Table Flip Meme", "https://memes.test/flip", "table flip angry")));
        when(mockedHtml.fetch(anyString())).thenReturn(new FetchedPage(
                "https://memes.test/flip", "https://memes.test/flip", FetchStatus.OK, 200,
                "Table Flip Angry Meme", "table flip angry table flip meme", "", List.of()));
        when(mockedTavily.searchImages(anyString(), anyInt())).thenAnswer(inv -> new ImageSearchResult(
                inv.getArgument(0),
                List.of(new ImageCandidate("https://i.imgflip.com/table-flip.jpg", "https://imgflip.com/m/flip",
                        "Table Flip Meme", "table flip angry meme", 1, 1, inv.getArgument(0), ImageCandidate.Origin.RESULT_PAGE)),
                1, 1, 0, 0));

        var mvc = MockMvcBuilders.webAppContextSetup(context).build();

        // /search 支援純顏文字搜尋並顯示顏文字語意轉譯提示
        mvc.perform(get("/search").param("q", "¯\\_(ツ)_/¯"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("顏文字語意轉譯")))
                .andExpect(content().string(containsString("shrug idk")));
        verify(mockedTavily).search("shrug idk");

        // /images 支援翻桌顏文字搜尋與語意轉譯提示
        mvc.perform(get("/images").param("q", "(╯°□°）╯︵ ┻━┻"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("顏文字語意轉譯")))
                .andExpect(content().string(containsString("table flip angry")));

        // /pages 支援顏文字自動拆出語意關鍵字並正確計分
        mvc.perform(get("/pages").param("q", "(╯°□°）╯︵ ┻━┻"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("顏文字語意轉譯")))
                .andExpect(content().string(containsString("table ×1.0")))
                .andExpect(content().string(containsString("flip ×1.0")))
                .andExpect(content().string(containsString("angry ×1.0")));

        // /sites 支援顏文字探索與語意轉譯提示
        mvc.perform(get("/sites").param("q", "(╯°□°）╯︵ ┻━┻"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("顏文字語意轉譯")))
                .andExpect(content().string(containsString("table flip angry")));
    }
}
