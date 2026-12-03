package tw.edu.nccu.memedetective.image;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class MemeFusionTest {
    private static ImageCandidate c(String img, int rank, String q) {
        return new ImageCandidate(img, "", "", "", rank, rank, q, ImageCandidate.Origin.TOP_LEVEL);
    }

    private static ImageSearchResult res(String q, ImageCandidate... cs) {
        return new ImageSearchResult(q, List.of(cs), cs.length, 0, cs.length, 0);
    }

    @Test
    void aliasFindsChineseAndEnglish() {
        assertFalse(MemeAliases.find("黑人問號").isEmpty());
        assertFalse(MemeAliases.find("I want the Huh Cat template").isEmpty());
        assertTrue(MemeAliases.find("今天天氣很好").isEmpty());
        assertTrue(MemeAliases.find(null).isEmpty());
        assertTrue(MemeAliases.size() >= 20);
    }

    @Test
    void plannerKeepsOriginalFirstAndCapsAtThree() {
        List<String> p = QueryPlanner.plan("黑人問號");
        assertEquals("黑人問號", p.get(0));
        assertTrue(p.size() >= 2 && p.size() <= QueryPlanner.MAX_QUERIES);
        assertEquals(p.size(), p.stream().map(String::toLowerCase).distinct().count());
        assertEquals(List.of("sunset"), QueryPlanner.plan("sunset").subList(0, 1));
        assertTrue(QueryPlanner.plan("   ").isEmpty());
    }

    @Test
    void fusionPrefersImagesFoundByManyQueries() {
        var a = res("q1", c("http://x/a.jpg", 1, "q1"), c("http://x/b.jpg", 2, "q1"));
        var b = res("q2", c("http://x/b.jpg", 1, "q2"), c("http://x/c.jpg", 2, "q2"));
        var f = ImageFusion.fuse("q1", List.of(a, b));
        List<ImageCandidate> out = f.result().candidates();
        assertEquals("http://x/b.jpg", out.get(0).imageUrl());
        assertEquals(3, out.size());
        assertEquals("q1", out.get(0).queryId());
        for (int i = 0; i < out.size(); i++) assertEquals(i + 1, out.get(i).apiRank());
    }

    @Test
    void singleListIsReturnedUnchanged() {
        var a = res("q", c("http://x/a.jpg", 1, "q"));
        assertSame(a, ImageFusion.fuse("q", List.of(a)).result());
    }
}
