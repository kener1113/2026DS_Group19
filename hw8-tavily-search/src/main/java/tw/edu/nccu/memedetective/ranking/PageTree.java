package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/**
 * BFS 第一次發現關係所構成的「探索樹」，不是網站的完整結構：
 * 真實網站有迴圈與交叉連結，這裡每個網址只出現一次，掛在第一個發現它的父節點下。
 *
 * <p>SiteScore = RootScore + α × Average(Top-N 相關子頁分數)。
 * 「相關子頁」= 根以外、成功抓取且 PageScore &gt; 0 的頁面；不足 N 頁時用實際頁數平均，沒有則為 0。
 * 根頁面抓取失敗時，SiteScore 為 Missing（{@link #hasSiteScore()} 為 false）。
 */
public class PageTree {
    public static final double DEFAULT_ALPHA = 0.5;
    public static final int DEFAULT_TOP_N = 3;

    private final PageNode root;
    private final List<PageNode> bfsOrder = new ArrayList<>();
    private final List<String> notes = new ArrayList<>();
    private String host = "";
    private double siteScore;
    private double childAverage;
    private List<PageNode> topChildren = List.of();
    private boolean hasSiteScore;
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
        PriorityQueue<PageNode> minHeap = new PriorityQueue<>(
                (a, b) -> a.getScore() != b.getScore() ? Double.compare(a.getScore(), b.getScore())
                        : Integer.compare(b.getInputOrder(), a.getInputOrder()));
        for (PageNode n : bfsOrder) {
            if (n == root || n.getFetchStatus() != FetchStatus.OK || n.getScore() <= 0) continue;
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
