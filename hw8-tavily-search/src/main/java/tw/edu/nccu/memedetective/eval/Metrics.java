package tw.edu.nccu.memedetective.eval;

import java.util.List;

/**
 * 評估指標。rank 都是 1 起算，0 代表候選中沒有。
 * <ul>
 *   <li>Recall@K：EXACT 是否在前 K 名。</li>
 *   <li>Exact Hit@1：第 1 名是否為 EXACT。</li>
 *   <li>MRR@10：第一個 EXACT 名次的倒數，超過 10 名為 0。</li>
 *   <li>Template Hit@5：前 5 名是否有 EXACT 或 TEMPLATE。</li>
 * </ul>
 */
public final class Metrics {
    private Metrics() {}

    /** 第一個符合標記的名次；labels 依排序後順序排列。 */
    public static int firstRank(List<Label> ranked, boolean includeTemplate) {
        for (int i = 0; i < ranked.size(); i++) {
            Label l = ranked.get(i);
            if (l == Label.EXACT || (includeTemplate && l == Label.TEMPLATE)) return i + 1;
        }
        return 0;
    }

    public static boolean recallAt(int exactRank, int k) {
        return exactRank > 0 && exactRank <= k;
    }

    public static double reciprocalRankAt10(int exactRank) {
        return exactRank > 0 && exactRank <= 10 ? 1.0 / exactRank : 0;
    }

    /** 一個方法在所有案例上的平均。 */
    public record Summary(String variant, int cases, int inPool, double recall5, double recall10,
                          double hit1, double mrr10, double templateHit5, int better, int same, int worse) {}

    public static Summary summarize(String variant, List<int[]> perCase, List<Integer> baselineExactRanks) {
        int n = perCase.size();
        int inPool = 0, r5 = 0, r10 = 0, h1 = 0, t5 = 0, better = 0, same = 0, worse = 0;
        double mrr = 0;
        for (int i = 0; i < n; i++) {
            int exact = perCase.get(i)[0];
            int tmpl = perCase.get(i)[1];
            if (exact > 0) inPool++;
            if (recallAt(exact, 5)) r5++;
            if (recallAt(exact, 10)) r10++;
            if (exact == 1) h1++;
            if (tmpl > 0 && tmpl <= 5) t5++;
            mrr += reciprocalRankAt10(exact);
            int base = baselineExactRanks.get(i);
            if (exact == 0 && base == 0) continue; // 目標不在候選池：排序無從比較
            if (exact == base) same++;
            else if (base == 0 || (exact > 0 && exact < base)) better++;
            else worse++;
        }
        return new Summary(variant, n, inPool, ratio(r5, n), ratio(r10, n), ratio(h1, n), n == 0 ? 0 : mrr / n,
                ratio(t5, n), better, same, worse);
    }

    private static double ratio(int a, int n) {
        return n == 0 ? 0 : (double) a / n;
    }
}
