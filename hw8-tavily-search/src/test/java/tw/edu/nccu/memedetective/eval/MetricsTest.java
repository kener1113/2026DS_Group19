package tw.edu.nccu.memedetective.eval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MetricsTest {
    @Test
    void firstRankSkipsTemplateUnlessAsked() {
        List<Label> ranked = List.of(Label.NO, Label.TEMPLATE, Label.EXACT);
        assertEquals(3, Metrics.firstRank(ranked, false));
        assertEquals(2, Metrics.firstRank(ranked, true));
        assertEquals(0, Metrics.firstRank(List.of(Label.NO), false));
    }

    @Test
    void recallAndReciprocalRank() {
        assertTrue(Metrics.recallAt(5, 5));
        assertFalse(Metrics.recallAt(6, 5));
        assertFalse(Metrics.recallAt(0, 5));
        assertEquals(0.25, Metrics.reciprocalRankAt10(4), 1e-9);
        assertEquals(0, Metrics.reciprocalRankAt10(11), 1e-9);
        assertEquals(0, Metrics.reciprocalRankAt10(0), 1e-9);
    }

    @Test
    void summaryAveragesAndComparesToBaseline() {
        // 四個案例：第一名、第三名、第十二名、不在池中
        List<int[]> ranks = List.of(new int[] {1, 1}, new int[] {3, 2}, new int[] {12, 4}, new int[] {0, 0});
        List<Integer> baseline = List.of(2, 3, 8, 0);
        Metrics.Summary s = Metrics.summarize("x", ranks, baseline);
        assertEquals(4, s.cases());
        assertEquals(3, s.inPool());
        assertEquals(0.5, s.recall5(), 1e-9);
        assertEquals(0.5, s.recall10(), 1e-9);
        assertEquals(0.25, s.hit1(), 1e-9);
        assertEquals((1 + 1.0 / 3) / 4, s.mrr10(), 1e-9);
        assertEquals(0.75, s.templateHit5(), 1e-9);
        assertEquals(1, s.better());
        assertEquals(1, s.same());
        assertEquals(1, s.worse()); // 第 4 個案例兩邊都不在池中，不計
    }
}
