package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.Doc;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.RelatedTerm;

class RelatedTermExtractorTest {
    private static List<String> terms(List<RelatedTerm> r) {
        return r.stream().map(RelatedTerm::term).toList();
    }

    @Test
    void prefersTermsSharedByTopSitesButRareInTheRest() {
        List<Doc> top = List.of(
                new Doc("a.test", "This is fine dog meme. The dog sits in a burning room drinking coffee. KC Green comic."),
                new Doc("b.test", "KC Green drew the burning room comic; the dog says this is fine."),
                new Doc("c.test", "Gunshow comic by KC Green: dog, coffee, burning room. It perfectly captures life."));
        List<Doc> rest = List.of(new Doc("d.test", "Dog food coupons and dog toys."), new Doc("e.test", "Coffee shop menu with coffee beans."));
        List<String> t = terms(RelatedTermExtractor.extract(top, rest, List.of("dog", "meme"), 5));
        assertTrue(t.subList(0, 3).contains("kc green"), t.toString()); // 3/3 前段網站、0 其餘；片語取代單字 green
        assertTrue(t.contains("burning room"), t.toString());
        assertFalse(t.contains("green"), "被 kc green 涵蓋");
        assertFalse(t.contains("dog"), "查詢詞不列入");
        assertTrue(!t.contains("coffee") || t.indexOf("coffee") > t.indexOf("comic"), "coffee 在其餘網站也常見，分數較低：" + t);
    }

    @Test
    void siteNavigationOnOneHostIsNotARelatedTerm() {
        // 實測：前段網頁都來自 memes.tw，選單文字（取消、全部、升級）在每頁都出現
        List<Doc> top = List.of(
                new Doc("memes.tw", "黑人問號 梗圖 取消 全部 升級 街頭字典"),
                new Doc("memes.tw", "黑人問號 梗圖 取消 全部 升級 街頭字典 籃球員"),
                new Doc("news.test", "黑人問號 梗圖 來自籃球員 Nick Young 的表情"));
        List<String> t = terms(RelatedTermExtractor.extract(top, List.of(), List.of("黑人問號", "梗圖"), 10));
        assertFalse(t.contains("取消") || t.contains("全部") || t.contains("升級"), t.toString());
        assertTrue(t.contains("籃球員"), t.toString());
    }

    @Test
    void chineseSiteUiWordsSharedByManySitesAreStopped() {
        List<Doc> top = List.of(new Doc("a", "黑人問號 使用 搜尋 內容 標籤 迷因"), new Doc("b", "黑人問號 使用 搜尋 內容 標籤 迷因 籃球"));
        List<String> t = terms(RelatedTermExtractor.extract(top, List.of(), List.of("黑人問號"), 10));
        assertTrue(t.contains("迷因"), t.toString());
        assertFalse(t.contains("使用") || t.contains("搜尋") || t.contains("內容") || t.contains("標籤"), t.toString());
    }

    @Test
    void oneSiteIsNotEnough() {
        List<Doc> top = List.of(new Doc("memes.tw", "蛤貓 素材 創作"), new Doc("memes.tw", "蛤貓 素材 創作"));
        assertTrue(RelatedTermExtractor.extract(top, List.of(), List.of("梗圖"), 5).isEmpty());
    }

    @Test
    void chineseNgramsKeepLongestSkipFunctionCharsAndSplitAtQuery() {
        List<Doc> top = List.of(new Doc("a", "蛤貓梗圖產生器：白貓頭上有蛤字，七彩背景"), new Doc("b", "這隻蛤貓在七彩背景前面，梗圖產生器"),
                new Doc("c", "蛤貓的原影片來自抖音"));
        List<String> t = terms(RelatedTermExtractor.extract(top, List.of(), List.of("白貓", "梗圖"), 10));
        assertTrue(t.get(0).equals("蛤貓"), t.toString());
        assertTrue(t.contains("七彩背景"), t.toString());
        assertFalse(t.contains("圖產生器"), "查詢詞「梗圖」處要斷開：" + t);
        assertFalse(t.contains("七彩"), "被「七彩背景」涵蓋");
        assertFalse(t.stream().anyMatch(s -> s.endsWith("的") || s.startsWith("的")), t.toString());
    }

    @Test
    void queryOverlapRules() {
        assertTrue(RelatedTermExtractor.overlapsQuery("cat meme", Set.of("cat")));
        assertFalse(RelatedTermExtractor.overlapsQuery("category", Set.of("cat")));
        assertTrue(RelatedTermExtractor.overlapsQuery("this is", Set.of("this is fine")));
        assertFalse(RelatedTermExtractor.overlapsQuery("蛤貓", Set.of("蛤")));
        assertTrue(RelatedTermExtractor.overlapsQuery("梗圖", Set.of("梗圖")));
        assertTrue(RelatedTermExtractor.overlapsQuery("白貓梗", Set.of("白貓")));
    }
}
