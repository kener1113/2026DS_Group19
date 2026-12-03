package tw.edu.nccu.memedetective.ranking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.RelatedTerm;

class RelatedTermExtractorTest {
    private static List<String> terms(List<RelatedTerm> r) {
        return r.stream().map(RelatedTerm::term).toList();
    }

    @Test
    void prefersTermsSharedByTopPagesButRareInTheRest() {
        List<String> top = List.of(
                "This is fine dog meme. The dog sits in a burning room drinking coffee. KC Green comic.",
                "KC Green drew the burning room comic; the dog says this is fine.",
                "Gunshow comic by KC Green: dog, coffee, burning room.");
        List<String> rest = List.of("Dog food coupons and dog toys.", "Coffee shop menu with coffee beans.");
        List<RelatedTerm> r = RelatedTermExtractor.extract(top, rest, List.of("dog", "meme"), 5);
        List<String> t = terms(r);
        assertTrue(t.subList(0, 3).contains("kc green"), t.toString()); // 3/3 高分頁、0 低分頁；片語取代單字 green
        assertTrue(t.contains("burning room"), t.toString());
        assertFalse(t.contains("green"), "被 kc green 涵蓋");
        assertFalse(t.contains("dog"), "查詢詞不列入");
        assertTrue(!t.contains("coffee") || t.indexOf("coffee") > t.indexOf("comic"), "coffee 在低分頁也常見，分數較低：" + t);
    }

    @Test
    void chineseNgramsKeepLongestAndSkipFunctionCharEdges() {
        List<String> top = List.of("蛤貓梗圖：白貓頭上有蛤字，七彩背景", "這隻蛤貓在七彩背景前面", "蛤貓的原影片來自抖音");
        List<RelatedTerm> r = RelatedTermExtractor.extract(top, List.of(), List.of("白貓", "梗圖"), 10);
        List<String> t = terms(r);
        assertEquals("蛤貓", t.get(0), t.toString());
        assertTrue(t.contains("七彩背景"), t.toString());
        assertFalse(t.contains("七彩"), "被「七彩背景」涵蓋");
        assertFalse(t.stream().anyMatch(s -> s.endsWith("的") || s.startsWith("的")), t.toString());
    }

    @Test
    void singlePageTermsAreNoise() {
        List<RelatedTerm> r = RelatedTermExtractor.extract(List.of("alpha bravo", "charlie delta"), List.of(), List.of(), 5);
        assertTrue(r.isEmpty(), r.toString());
        assertEquals(List.of("alpha"), terms(RelatedTermExtractor.extract(List.of("alpha"), List.of(), List.of(), 5)));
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
