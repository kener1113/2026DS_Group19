package tw.edu.nccu.memedetective;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
class EmojiSearchTest {
    @Autowired
    private WebApplicationContext context;
    @MockitoBean
    private TavilySearchService mockedTavily;
    @MockitoBean
    private HtmlHandler mockedHtml;

    @Test
    void emojiCatalogTranslatesCuratedRepeatedMixedAndFallbackEmojis() {
        assertTrue(EmojiCatalog.hasEmoji("😭🐱"));
        assertFalse(EmojiCatalog.hasEmoji("cat meme 白貓"));

        // 連打多個相同 Emoji 會自動去重，避免送出重複字串給 Tavily
        assertEquals("laughing crying", EmojiCatalog.toSearchQuery("😂😂😂"));
        assertEquals("cat crying", EmojiCatalog.toSearchQuery("🐱😭"));
        assertEquals("dog fire", EmojiCatalog.toSearchQuery("🐶🔥"));
        assertEquals("白貓 哭", EmojiCatalog.toSearchQuery("白貓 😭"));

        // 支援變體選擇器 FE0F 與膚色修飾符、ZWJ 複合表情
        assertEquals("heart love", EmojiCatalog.toSearchQuery("❤️"));
        assertEquals("thumbs up", EmojiCatalog.toSearchQuery("👍🏻"));
        assertEquals("family", EmojiCatalog.toSearchQuery("👨‍👩‍👧‍👦"));

        // 未收錄的冷門 Unicode Emoji 自動以 Unicode 名稱推導語意詞
        String sloth = EmojiCatalog.toSearchQuery("🦥");
        assertTrue(sloth.contains("sloth"), "冷門 Emoji 應透過 Unicode 名稱自動推導，實際：" + sloth);

        // 國旗 Emoji 自動解析國家名稱（中／英依語境分流）
        assertEquals("taiwan", EmojiCatalog.toSearchQuery("🇹🇼"));
        assertEquals("japan", EmojiCatalog.toSearchQuery("🇯🇵"));
        assertTrue(EmojiCatalog.toSearchQuery("梗圖 🇹🇼").contains("台灣"));

        // 孤立膚色修飾符、鍵帽組合符與非 Emoji ZWJ 不可拋出例外或誤吞字母
        assertFalse(EmojiCatalog.hasEmoji("🏻"));
        assertTrue(EmojiCatalog.lookup("🏻").isEmpty());
        assertEquals("🏻", EmojiCatalog.toSearchQuery("🏻"));
        assertEquals(List.of("1"), EmojiCatalog.tokenizePreservingEmoji("1️⃣"));
        assertEquals(List.of("🐱", "cat"), EmojiCatalog.tokenizePreservingEmoji("🐱\u200Dcat"));

        // 腳本補強查詢也正確處理 Emoji
        assertEquals("cat crying meme", SitePolicy.memeQueryFor("🐱😭"));
        assertEquals("白貓 哭 梗圖", SitePolicy.memeQueryFor("白貓 😭"));
    }

    @Test
    void queryTermsAndQueryExpanderPreserveAndExpandEmojis() {
        // QueryTerms 不得把 Emoji 當標點切除，且能為 /pages、/sites 產生可計分的語意關鍵字
        assertEquals("🐱", QueryTerms.stripEdgePunctuation("🐱"));
        assertEquals(List.of("dog", "fire"), QueryTerms.keywordsFromQuery("🐶🔥"));
        assertEquals(List.of("白貓", "哭"), QueryTerms.keywordsFromQuery("白貓😭"));

        // QueryExpander 保留 Emoji 作為概念，並自動掛上中／英與梗圖別名變體供 ImageRanker 計分
        List<QueryTerm> terms = QueryExpander.expand("🐱😭");
        assertEquals(List.of("🐱", "😭"), terms.stream().map(QueryTerm::term).toList());
        assertTrue(terms.get(0).variants().contains("cat"));
        assertTrue(terms.get(0).variants().contains("貓"));
        assertTrue(terms.get(1).variants().contains("crying"));

        // ImageRanker 能用 Emoji 概念命中英文梗圖描述與檔名
        HtmlHandler offline = org.mockito.Mockito.mock(HtmlHandler.class);
        when(offline.fetch(anyString())).thenAnswer(i -> FetchedPage.failure(i.getArgument(0), FetchStatus.HTTP_ERROR, 403, "403"));
        ImageSearchResult res = new ImageSearchResult("🐱😭", List.of(
                new ImageCandidate("https://blog.test/random.jpg", "https://blog.test/a", "Random weather", "sunny sky", 1, 1, "🐱😭", ImageCandidate.Origin.RESULT_PAGE),
                new ImageCandidate("https://i.imgflip.com/crying-cat-meme.jpg", "https://imgflip.com/m/crying-cat", "Crying Cat Meme", "a crying white cat meme", 2, 2, "🐱😭", ImageCandidate.Origin.RESULT_PAGE)
        ), 2, 2, 0, 0);
        ImageRanking ranking = new ImageRanker(offline).rank(res, 1.0, 1.0);
        assertEquals("https://i.imgflip.com/crying-cat-meme.jpg", ranking.images().get(0).candidate().imageUrl());
    }

    @Test
    void endpointsTranslateEmojiQueriesAndShowFriendlyNotice() throws Exception {
        when(mockedTavily.search("laughing crying")).thenReturn(List.of(
                new TavilySearchService.Result("Laughing Crying Meme", "https://memes.test/joy", "laughing crying")));
        when(mockedTavily.search("cat crying meme")).thenReturn(List.of(
                new TavilySearchService.Result("Crying Cat", "https://memes.test/crying-cat", "crying cat")));
        when(mockedHtml.fetch(anyString())).thenReturn(new FetchedPage(
                "https://memes.test/crying-cat", "https://memes.test/crying-cat", FetchStatus.OK, 200,
                "Crying Cat Meme", "cat crying cat crying meme", "", List.of()));
        when(mockedTavily.searchImages(anyString(), anyInt())).thenAnswer(inv -> new ImageSearchResult(
                inv.getArgument(0),
                List.of(new ImageCandidate("https://i.imgflip.com/crying-cat.jpg", "https://imgflip.com/m/1",
                        "Crying Cat Meme", "crying cat meme", 1, 1, inv.getArgument(0), ImageCandidate.Origin.RESULT_PAGE)),
                1, 1, 0, 0));

        var mvc = MockMvcBuilders.webAppContextSetup(context).build();

        // /search 支援純 Emoji 搜尋並顯示語意轉譯提示
        mvc.perform(get("/search").param("q", "😂😂😂"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("表情符號語意轉譯")))
                .andExpect(content().string(containsString("laughing crying")));
        verify(mockedTavily).search("laughing crying");

        // /images 支援 Emoji 搜尋並以原 Emoji 概念＋變體重排
        mvc.perform(get("/images").param("q", "🐱😭"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("表情符號語意轉譯")))
                .andExpect(content().string(containsString("cat crying")));

        // /pages 支援 Emoji 搜尋並以語意關鍵字對真實網頁計分（不會全 0）
        mvc.perform(get("/pages").param("q", "🐱😭"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("表情符號語意轉譯")))
                .andExpect(content().string(containsString("cat ×1.0")))
                .andExpect(content().string(containsString("crying ×1.0")));
    }
}
