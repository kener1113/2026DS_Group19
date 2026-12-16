package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class SiteExplorerTest {
    private static final String S = "https://site.test";
    private final Map<String, FetchedPage> pages = new HashMap<>();
    private final List<String> fetched = new ArrayList<>();

    private void page(String path, String text, String... links) {
        List<String> abs = new ArrayList<>();
        for (String l : links) abs.add(l.startsWith("http") ? l : S + l);
        pages.put(S + path, new FetchedPage(S + path, S + path, FetchStatus.OK, 200, path, text, "", abs));
    }

    private HtmlHandler handler(String robots) {
        HtmlHandler h = mock(HtmlHandler.class);
        when(h.fetchRobotsTxt(any(URI.class))).thenReturn(robots);
        when(h.fetch(anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            fetched.add(u);
            return pages.getOrDefault(u, FetchedPage.failure(u, FetchStatus.HTTP_ERROR, 404, "HTTP 404"));
        });
        return h;
    }

    private static final List<Keyword> KS = List.of(new Keyword("cat", 2), new Keyword("meme", 1));

    @Test
    void bfsBuildsTreeVisitsOnceAndComputesSiteScore() {
        page("/", "cat meme", "/a", "/b", "/a#top", "https://other.test/x", "/logo.png", "/");
        page("/a", "cat cat", "/c", "/", "/b");        // 指回根與兄弟：不應重複訪問
        page("/b", "meme", "/c", "/d");
        page("/c", "cat cat cat meme", "/e");           // 深度 2，不再展開
        page("/d", "nothing");

        PageTree t = new SiteExplorer(handler(null)).explore(S + "/", KS, SiteExplorer.Limits.DEFAULT);

        assertEquals(List.of(S + "/", S + "/a", S + "/b", S + "/c", S + "/d"), fetched); // 逐層 BFS 順序，各一次
        assertEquals(List.of(0, 1, 1, 2, 2), t.getBfsOrder().stream().map(PageNode::getDepth).toList());
        assertEquals(S + "/a", t.getBfsOrder().get(3).getParent().getUrl()); // /c 掛在第一個發現它的 /a 下
        assertEquals("site.test", t.getHost());
        // Root = cat×2 + meme×1 = 3；子頁 /c=7、/a=4、/b=1、/d=0 → Top-3 = 7,4,1 平均 4 → 3 + 0.5×4 = 5
        assertEquals(3.0, t.getRoot().getScore());
        assertEquals(4.0, t.getChildAverage());
        assertEquals(5.0, t.getSiteScore());
        assertEquals(List.of(S + "/c", S + "/a", S + "/b"), t.getTopChildren().stream().map(PageNode::getUrl).toList());
        assertTrue(t.getNotes().stream().anyMatch(n -> n.contains("深度上限 2")));
        assertEquals(List.of(S + "/", S + "/a", S + "/c", S + "/b", S + "/d"), t.preorder().stream().map(PageNode::getUrl).toList());
    }

    @Test
    void respectsPageLimitAndRecordsTruncation() {
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 15; i++) many.add("/p" + i);
        page("/", "cat", many.toArray(String[]::new));
        for (int i = 0; i < 15; i++) page("/p" + i, "meme");

        PageTree t = new SiteExplorer(handler(null)).explore(S + "/", KS, new SiteExplorer.Limits(2, 6, 10));
        assertEquals(6, t.getBfsOrder().size());
        assertEquals(6, fetched.size());
        assertTrue(t.getNotes().stream().anyMatch(n -> n.contains("每站 6 頁上限，略過 10 個")), t.getNotes().toString());
    }

    @Test
    void respectsLinksPerPageLimit() {
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 15; i++) many.add("/p" + i);
        page("/", "cat", many.toArray(String[]::new));
        PageTree t = new SiteExplorer(handler(null)).explore(S + "/", KS, new SiteExplorer.Limits(2, 50, 10));
        assertEquals(11, t.getBfsOrder().size());
        assertEquals(S + "/p9", t.getBfsOrder().get(10).getUrl());
        assertTrue(t.getNotes().stream().anyMatch(n -> n.contains("每頁最多 10 個新連結，略過 5 個")), t.getNotes().toString());
    }

    @Test
    void robotsDisallowedPagesAreMarkedNotFetched() {
        page("/", "cat", "/private/x", "/ok");
        page("/ok", "cat");
        page("/private/x", "cat cat cat cat");
        HtmlHandler h = handler("User-agent: *\nDisallow: /private/\n");
        PageTree t = new SiteExplorer(h).explore(S + "/", KS, SiteExplorer.Limits.DEFAULT);
        verify(h, never()).fetch(S + "/private/x");
        PageNode p = t.getBfsOrder().stream().filter(n -> n.getUrl().endsWith("/private/x")).findFirst().orElseThrow();
        assertEquals(FetchStatus.ROBOTS_DISALLOWED, p.getFetchStatus());
        assertEquals(2.0 + 0.5 * 2.0, t.getSiteScore());
    }

    @Test
    void failedRootMeansMissingSiteScoreAndRankedLast() {
        page("/", "cat cat", "/a");
        page("/a", "cat");
        SiteExplorer ex = new SiteExplorer(handler(null));
        List<PageTree> r = ex.rankSites(List.of("https://down.test/", S + "/"), KS, SiteExplorer.Limits.DEFAULT);
        assertEquals(S + "/", r.get(0).getRoot().getUrl());
        assertEquals(1, r.get(0).getRank());
        assertFalse(r.get(1).hasSiteScore());
        assertEquals(0, r.get(1).getRank());
    }

    @Test
    void redirectToVisitedPageIsMarkedDuplicate() {
        page("/", "cat", "/old");
        pages.put(S + "/old", new FetchedPage(S + "/old", S + "/", FetchStatus.OK, 200, "", "cat cat cat", "", List.of()));
        PageTree t = new SiteExplorer(handler(null)).explore(S + "/", KS, SiteExplorer.Limits.DEFAULT);
        assertEquals(FetchStatus.DUPLICATE, t.getBfsOrder().get(1).getFetchStatus());
        assertEquals(2.0, t.getSiteScore());
    }

    @Test
    void normalizeForVisitedSet() {
        assertEquals("https://a.test/x", SiteExplorer.normalize("HTTPS://A.test:443/x/"));
        assertEquals("https://a.test/", SiteExplorer.normalize("https://a.test"));
        assertEquals("http://a.test:8080/x?q=1", SiteExplorer.normalize("http://a.test:8080/x?q=1"));
    }

    @Test
    void siteWideGenericKeywordCannotInflateSiteScore() {
        // 模擬 imgflip：每頁都有 meme；無關梗圖子頁 meme 很多，只有一頁真的提到 fire
        List<Keyword> ks = List.of(new Keyword("dog", 2), new Keyword("fire", 2), new Keyword("meme", 1));
        page("/", "dog fire this is fine meme meme", "/kid", "/pigeon", "/drake", "/cat", "/fine2");
        page("/kid", "success kid meme meme meme meme meme meme meme meme meme meme");          // 10
        page("/pigeon", "is this a pigeon meme meme meme meme meme meme meme meme");            // 8
        page("/drake", "drake meme meme meme meme meme meme");                                  // 6
        page("/cat", "cat meme");                                                               // 1
        page("/fine2", "this is fine fire meme");                                               // 3

        PageTree t = new SiteExplorer(handler(null)).explore(S + "/", ks, SiteExplorer.Limits.DEFAULT);
        assertEquals(java.util.Set.of("meme"), t.getGenericTerms());
        assertEquals(List.of(S + "/fine2"), t.getTopChildren().stream().map(PageNode::getUrl).toList());
        assertEquals(4, t.getExcludedChildren());
        // Root = 2 + 2 + 2 = 6；只有 /fine2 = 3 → 6 + 0.5 × 3 = 7.5（舊算法會是 6 + 0.5 × 8 = 10）
        assertEquals(7.5, t.getSiteScore());
        assertTrue(t.getNotes().stream().anyMatch(n -> n.contains("全站共通關鍵字") && n.contains("meme")));
        assertEquals(10.0, t.getBfsOrder().get(1).getScore()); // 子頁自己的 PageScore 不變
    }

    @Test
    void genericRuleNeedsEnoughPagesAndFallsBackWhenAllKeywordsGeneric() {
        page("/", "meme", "/a");
        page("/a", "meme meme");
        PageTree small = new SiteExplorer(handler(null)).explore(S + "/", KS, SiteExplorer.Limits.DEFAULT);
        assertTrue(small.getGenericTerms().isEmpty()); // 不到 5 頁不判定
        assertEquals(1, small.getTopChildren().size());

        pages.clear();
        page("/", "meme", "/a", "/b", "/c", "/d");
        for (String p : List.of("/a", "/b", "/c", "/d")) page(p, "meme meme");
        PageTree all = new SiteExplorer(handler(null)).explore(S + "/", List.of(new Keyword("meme", 1)), SiteExplorer.Limits.DEFAULT);
        assertEquals(java.util.Set.of("meme"), all.getGenericTerms());
        assertEquals(3, all.getTopChildren().size());
        assertEquals(1 + 0.5 * 2, all.getSiteScore());
    }

    @Test
    void rankSitesIsolatesUnexpectedSiteErrors() {
        HtmlHandler flaky = new HtmlHandler() {
            @Override public String fetchRobotsTxt(URI siteRoot) { return null; }
            @Override public FetchedPage fetch(String url) {
                if (url.contains("boom.test")) throw new RuntimeException("unexpected");
                return new FetchedPage(url, url, FetchStatus.OK, 200, "OK", "cat meme", "", List.of());
            }
        };
        List<PageTree> trees = new SiteExplorer(flaky).rankSites(
                List.of("https://boom.test/", "https://ok.test/"), KS, SiteExplorer.Limits.DEFAULT);
        assertEquals(2, trees.size());
        assertEquals("ok.test", trees.get(0).getHost());
        assertEquals(1, trees.get(0).getRank());
        assertFalse(trees.get(1).hasSiteScore());
        assertEquals(FetchStatus.NETWORK_ERROR, trees.get(1).getRoot().getFetchStatus());
    }

    @Test
    void parallelLevelBatchedBfsPreservesExactTreeAndSpeedsUpCrawl() {
        page("/", "cat meme", "/a", "/b", "/c", "/d");
        page("/a", "cat cat", "/e");
        page("/b", "meme", "/e", "/f");
        page("/c", "cat", "/g");
        page("/d", "nothing");
        page("/e", "cat cat cat");
        page("/f", "meme");
        page("/g", "cat");

        HtmlHandler slow = mock(HtmlHandler.class);
        when(slow.fetchRobotsTxt(any(URI.class))).thenAnswer(inv -> {
            Thread.sleep(100);
            return null;
        });
        when(slow.fetch(anyString())).thenAnswer(inv -> {
            String u = inv.getArgument(0);
            Thread.sleep(100);
            return pages.getOrDefault(u, FetchedPage.failure(u, FetchStatus.HTTP_ERROR, 404, "404"));
        });

        PageTree seq = new SiteExplorer(handler(null), BackendExecutors.shared(), 1).explore(S + "/", KS, SiteExplorer.Limits.DEFAULT);
        long t0 = System.nanoTime();
        PageTree par = new SiteExplorer(slow, BackendExecutors.shared(), 4).explore(S + "/", KS, SiteExplorer.Limits.DEFAULT);
        long elapsedMs = (System.nanoTime() - t0) / 1_000_000L;

        assertEquals(seq.getSiteScore(), par.getSiteScore());
        assertEquals(seq.getBfsOrder().stream().map(PageNode::getUrl).toList(),
                par.getBfsOrder().stream().map(PageNode::getUrl).toList());
        assertEquals(seq.preorder().stream().map(PageNode::getUrl).toList(),
                par.preorder().stream().map(PageNode::getUrl).toList());
        // 8 頁＋robots.txt 循序需 ~900ms，平行批次（root+robots 100ms + 層1 100ms + 層2 100ms）應遠小於 700ms
        assertTrue(elapsedMs < 700, "平行 BFS 應顯著加速，實際耗時 " + elapsedMs + " ms");
    }
}
