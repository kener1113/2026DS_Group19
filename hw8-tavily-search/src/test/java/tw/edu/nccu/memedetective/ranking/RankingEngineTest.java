package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;

class RankingEngineTest {
    private static FetchedPage ok(String url, String text) {
        return new FetchedPage(url, url, FetchStatus.OK, 200, url, text, "");
    }

    @Test
    void proposalExampleScoresNine() {
        // Proposal 3.3：cat count 2 × 2 + woman 1 × 2 + meme 3 × 1 = 9
        List<Keyword> ks = List.of(new Keyword("cat", 2), new Keyword("woman", 2), new Keyword("meme", 1));
        List<KeywordMatch> m = RankingEngine.countAll("cat woman meme cat meme meme", ks);
        assertEquals(List.of(2, 1, 3), m.stream().map(KeywordMatch::count).toList());
        assertEquals(9.0, m.stream().mapToDouble(KeywordMatch::contribution).sum());
    }

    @Test
    void ranksByScoreKeepsInputOrderOnTiesAndPutsFailuresLast() {
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetch("https://a.test")).thenReturn(ok("https://a.test", "cat"));            // 2
        when(html.fetch("https://b.test")).thenReturn(FetchedPage.failure("https://b.test", FetchStatus.HTTP_ERROR, 403, "HTTP 403"));
        when(html.fetch("https://c.test")).thenReturn(ok("https://c.test", "cat cat meme"));   // 5
        when(html.fetch("https://d.test")).thenReturn(ok("https://d.test", "meme meme"));      // 2，與 a 同分
        when(html.fetch("https://e.test")).thenReturn(ok("https://e.test", "nothing here"));   // 0

        List<Keyword> ks = List.of(new Keyword("cat", 2), new Keyword("meme", 1));
        List<PageNode> r = new RankingEngine(html).rankPages(
                List.of("https://a.test", "https://b.test", "https://c.test", "https://d.test", "https://e.test", "https://a.test"), ks);

        assertEquals(List.of("https://c.test", "https://a.test", "https://d.test", "https://e.test", "https://b.test"),
                r.stream().map(PageNode::getUrl).toList());
        assertEquals(List.of(1, 2, 3, 4, 0), r.stream().map(PageNode::getRank).toList());
        assertEquals(List.of(5.0, 2.0, 2.0, 0.0, 0.0), r.stream().map(PageNode::getScore).toList());
        assertEquals(FetchStatus.HTTP_ERROR, r.get(4).getFetchStatus());
        assertEquals(List.of(), r.get(4).getMatches());
    }

    @Test
    void validatesInput() {
        RankingEngine e = new RankingEngine(mock(HtmlHandler.class));
        List<Keyword> ks = List.of(new Keyword("cat", 1));
        assertThrows(IllegalArgumentException.class, () -> e.rankPages(List.of(" "), ks));
        assertThrows(IllegalArgumentException.class, () -> e.rankPages(List.of("https://a.test"), List.of()));
        List<String> many = java.util.stream.IntStream.range(0, 11).mapToObj(i -> "https://x" + i + ".test").toList();
        assertThrows(IllegalArgumentException.class, () -> e.rankPages(many, ks));
    }

    @Test
    void memeFirstPenalizesWikipediaTranslationAndCompressesLongNonMemePages() {
        HtmlHandler html = mock(HtmlHandler.class);
        when(html.fetch("https://zh.wikipedia.org/wiki/同齡人")).thenReturn(
                new FetchedPage("https://zh.wikipedia.org/wiki/同齡人", "https://zh.wikipedia.org/wiki/同齡人",
                        FetchStatus.OK, 200, "同齡人 - 維基百科", "都是同齡人 ".repeat(15), ""));
        when(html.fetch("https://glosbe.com/zh/en/都是同齡人")).thenReturn(
                new FetchedPage("https://glosbe.com/zh/en/都是同齡人", "https://glosbe.com/zh/en/都是同齡人",
                        FetchStatus.OK, 200, "都是同齡人 英文翻譯", "都是同齡人 ".repeat(12), ""));
        when(html.fetch("https://memes.tw/wtf/888")).thenReturn(
                new FetchedPage("https://memes.tw/wtf/888", "https://memes.tw/wtf/888",
                        FetchStatus.OK, 200, "都是同齡人 梗圖", "都是同齡人 都是同齡人 都是同齡人", ""));

        List<Keyword> ks = List.of(new Keyword("都是同齡人", 1));
        List<PageNode> r = new RankingEngine(html).rankPages(
                List.of("https://zh.wikipedia.org/wiki/同齡人", "https://glosbe.com/zh/en/都是同齡人", "https://memes.tw/wtf/888"),
                ks, true);

        assertEquals("https://memes.tw/wtf/888", r.get(0).getUrl());
        org.junit.jupiter.api.Assertions.assertTrue(r.get(0).getAdjustmentNote().contains("梗圖專門站"));
        org.junit.jupiter.api.Assertions.assertTrue(r.get(1).getAdjustmentNote().contains("×0.25"));
    }
}
