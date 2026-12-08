package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.PriorityQueue;

/**
 * BFS 第一次發現關係所構成的「探索樹」，不是網站的完整結構：
 * 真實網站有迴圈與交叉連結，這裡每個網址只出現一次，掛在第一個發現它的父節點下。
 *
 * <p>SiteScore = RootScore + α × Average(Top-N 相關子頁分數)。
 * 「相關子頁」= 根以外、成功抓取，且至少命中一個「非全站共通」關鍵字的頁面；不足 N 頁時用實際頁數平均，沒有則為 0。
 *
 * <p>全站共通關鍵字：成功抓取的頁面至少 {@value #GENERIC_MIN_PAGES} 頁時，出現在 ≥ {@value #GENERIC_DF_RATIO} 比例頁面的關鍵字
 * （例如梗圖網站每頁都有的 meme）。它只說明「這是梗圖網站」，不能證明某個子頁與查詢相關，
 * 所以不能單獨讓子頁進入 Top-N；但仍照常計入每一頁自己的 PageScore。
 * 用 HashMap 統計每個關鍵字出現在幾頁（document frequency）。
 * 根頁面抓取失敗時，SiteScore 為 Missing（{@link #hasSiteScore()} 為 false）。
 */
public class PageTree {
    public static final double DEFAULT_ALPHA = 0.5;
    public static final int DEFAULT_TOP_N = 3;
    public static final double GENERIC_DF_RATIO = 0.8;
    public static final int GENERIC_MIN_PAGES = 5;

    private final PageNode root;
    private final List<PageNode> bfsOrder = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private String host = "";
    private double siteScore;
    private double childAverage;
    private List<PageNode> topChildren = List.of();
    private Set<String> genericTerms = Set.of();
    private int excludedChildren;
    private boolean hasSiteScore;
    private String penaltyReason = "";
    private int rank;

    public PageTree(PageNode root) {
        this.root = root;
    }

    void addVisited(PageNode node) { bfsOrder.add(node); }

    void addNote(String note) { notes.add(note); }

    void setHost(String host) { this.host = host; }

    void setRank(int rank) { this.rank = rank; }

    /** 計算 SiteScore；Top-N 以大小為 N 的 min-heap 選出，O(m log N)。 */
    void computeSiteScore(double alpha, int topN) {
        if (root.getFetchStatus() != FetchStatus.OK) {
            hasSiteScore = false;
            siteScore = 0;
            return;
        }
        genericTerms = findGenericTerms();
        if (!genericTerms.isEmpty()) {
            notes.add("全站共通關鍵字（出現在 ≥ " + Math.round(GENERIC_DF_RATIO * 100) + "% 成功頁面）："
                    + String.join("、", genericTerms) + "；只命中這些字的子頁不列入 Top-" + topN);
        }
        boolean allGeneric = !bfsOrder.isEmpty() && root.getMatches().stream()
                .allMatch(m -> genericTerms.contains(m.keyword().term()));
        if (allGeneric && !genericTerms.isEmpty()) notes.add("所有關鍵字都是全站共通，改為只要求子頁 PageScore > 0");
        excludedChildren = 0;
        PriorityQueue<PageNode> minHeap = new PriorityQueue<>(
                (a, b) -> a.getScore() != b.getScore() ? Double.compare(a.getScore(), b.getScore())
                        : Integer.compare(b.getInputOrder(), a.getInputOrder()));
        for (PageNode n : bfsOrder) {
            if (n == root || n.getFetchStatus() != FetchStatus.OK || n.getScore() <= 0) continue;
            if (!allGeneric && !hitsSpecificKeyword(n)) {
                excludedChildren++;
                continue;
            }
            minHeap.add(n);
            if (minHeap.size() > topN) minHeap.poll();
        }
        List<PageNode> top = new ArrayList<>(minHeap);
        top.sort(RankingEngine.BY_SCORE_THEN_INPUT);
        topChildren = List.copyOf(top);
        childAverage = top.isEmpty() ? 0 : top.stream().mapToDouble(PageNode::getScore).average().orElse(0);
        siteScore = root.getScore() + alpha * childAverage;
        hasSiteScore = true;
    }

    /** document frequency：每個關鍵字出現在幾個成功抓取的頁面。 */
    private Set<String> findGenericTerms() {
        List<PageNode> ok = bfsOrder.stream().filter(n -> n.getFetchStatus() == FetchStatus.OK).toList();
        if (ok.size() < GENERIC_MIN_PAGES) return Set.of();
        Map<String, Integer> df = new HashMap<>();
        for (PageNode n : ok) {
            for (KeywordMatch m : n.getMatches()) {
                if (m.count() > 0) df.merge(m.keyword().term(), 1, Integer::sum);
            }
        }
        Set<String> out = new LinkedHashSet<>();
        for (KeywordMatch m : root.getMatches()) {
            String term = m.keyword().term();
            if (df.getOrDefault(term, 0) >= GENERIC_DF_RATIO * ok.size()) out.add(term);
        }
        return out;
    }

    private boolean hitsSpecificKeyword(PageNode n) {
        return n.getMatches().stream().anyMatch(m -> m.count() > 0 && !genericTerms.contains(m.keyword().term()));
    }

    /** 子頁是否列入 Top-N 的相關子頁候選（供頁面標示）。 */
    public boolean isRelatedChild(PageNode n) {
        return n != root && n.getFetchStatus() == FetchStatus.OK && n.getScore() > 0
                && (genericTerms.isEmpty() || hitsSpecificKeyword(n) || root.getMatches().stream()
                        .allMatch(m -> genericTerms.contains(m.keyword().term())));
    }

    void applyMemeFirstPolicy() {
        if (!hasSiteScore) return;
        boolean hasTopicTerms = root.getMatches().stream()
                .anyMatch(m -> !QueryTerms.isGenreTerm(m.keyword().term()));
        boolean hitTopic = hitsTopicTerm(root) || topChildren.stream().anyMatch(PageTree::hitsTopicTerm);

        // 與 /pages 對齊：僅命中格式詞（meme/梗圖等）卻未命中任何主題詞的網站，壓縮刷分並降權 ×0.35，不得拿梗圖站加權
        if (hasTopicTerms && !hitTopic && siteScore > 0) {
            if (siteScore > 5.0) {
                double compressed = 5.0 + Math.log1p(siteScore - 5.0) * 2.0;
                siteScore = compressed;
            }
            siteScore *= 0.35;
            penaltyReason = "僅命中格式詞、未命中主題詞 ×0.35";
            notes.add("梗圖優先降權：" + penaltyReason);
            return;
        }
        SitePolicy.Penalty penalty = SitePolicy.nonMemePagePenalty(root.getUrl(), root.getTitle());
        if (penalty.applied()) {
            siteScore *= penalty.factor();
            penaltyReason = penalty.reason() + " ×" + penalty.factor();
            notes.add("梗圖優先降權：" + penaltyReason);
            return;
        }
        String memeReason = SitePolicy.memePageReason(root.getUrl(), root.getTitle());
        if (!memeReason.isEmpty() && siteScore > 0) {
            siteScore *= SitePolicy.PAGE_MEME_BOOST;
            penaltyReason = memeReason + " ×" + SitePolicy.PAGE_MEME_BOOST;
            notes.add("梗圖優先加權：" + penaltyReason);
        }
    }

    private static boolean hitsTopicTerm(PageNode n) {
        return n != null && n.getMatches().stream()
                .anyMatch(m -> m.count() > 0 && !QueryTerms.isGenreTerm(m.keyword().term()));
    }

    public String getPenaltyReason() { return penaltyReason; }
    public Set<String> getGenericTerms() { return genericTerms; }
    public int getExcludedChildren() { return excludedChildren; }
    public boolean isTopChild(PageNode n) { return topChildren.contains(n); }

    public PageNode getRoot() { return root; }
    public List<PageNode> getBfsOrder() { return Collections.unmodifiableList(bfsOrder); }
    public List<String> getNotes() { return Collections.unmodifiableList(notes); }
    public String getHost() { return host; }
    public double getSiteScore() { return siteScore; }
    public double getChildAverage() { return childAverage; }
    public List<PageNode> getTopChildren() { return topChildren; }
    public boolean hasSiteScore() { return hasSiteScore; }
    public boolean isScored() { return hasSiteScore; }
    public int getRank() { return rank; }
    public int okCount() { return (int) bfsOrder.stream().filter(n -> n.getFetchStatus() == FetchStatus.OK).count(); }

    /** 依樹狀結構（前序）列出節點，方便頁面用縮排顯示。 */
    public List<PageNode> preorder() {
        List<PageNode> out = new ArrayList<>();
        java.util.ArrayDeque<PageNode> stack = new java.util.ArrayDeque<>();
        stack.push(root);
        while (!stack.isEmpty()) {
            PageNode n = stack.pop();
            out.add(n);
            List<PageNode> ch = n.getChildren();
            for (int i = ch.size() - 1; i >= 0; i--) stack.push(ch.get(i));
        }
        return out;
    }
}
