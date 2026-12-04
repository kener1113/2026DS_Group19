package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 一個真實網頁的分析結果。Stage 1 只用 url、匹配與分數；
 * parent、children、depth 預留給 Stage 2 的 PageTree / BFS Site Ranking。
 */
public class PageNode {
    private final String url;
    private final int inputOrder;
    private final int depth;
    private final PageNode parent;
    private final List<PageNode> children = new ArrayList<>();
    private FetchStatus fetchStatus;
    private int httpStatus;
    private String title = "";
    private String message = "";
    private String text = ""; // 可見文字，Stage 4 推導相關關鍵字用；頁面上不顯示
    private List<KeywordMatch> matches = List.of();
    private double score;
    private String adjustmentNote = "";
    private int rank; // 0 = 未排名（抓取失敗）

    public PageNode(String url, int inputOrder, int depth, PageNode parent) {
        this.url = url;
        this.inputOrder = inputOrder;
        this.depth = depth;
        this.parent = parent;
    }

    void applyFetch(FetchedPage page) {
        this.fetchStatus = page.status();
        this.httpStatus = page.httpStatus();
        this.title = page.title();
        this.message = page.message();
        this.text = page.text() == null ? "" : page.text();
    }

    void applyMatches(List<KeywordMatch> matches) {
        this.matches = List.copyOf(matches);
        this.score = matches.stream().mapToDouble(KeywordMatch::contribution).sum();
    }

    void applyScoreMultiplier(double factor, String note) {
        this.score *= factor;
        this.adjustmentNote = this.adjustmentNote.isEmpty() ? note : this.adjustmentNote + "；" + note;
    }

    void setRank(int rank) { this.rank = rank; }

    public void addChild(PageNode child) { children.add(child); }

    public String getUrl() { return url; }
    /** 只允許 http/https 網址在頁面上渲染成可點擊超連結，避免手動輸入 javascript: 等不安全協議。 */
    public boolean hasSafeUrl() {
        try {
            return HtmlHandler.isHttpUrl(java.net.URI.create(url));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
    public int getInputOrder() { return inputOrder; }
    public int getDepth() { return depth; }
    public PageNode getParent() { return parent; }
    public List<PageNode> getChildren() { return Collections.unmodifiableList(children); }
    public FetchStatus getFetchStatus() { return fetchStatus; }
    public int getHttpStatus() { return httpStatus; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String text() { return text; }
    public List<KeywordMatch> getMatches() { return matches; }
    public double getScore() { return score; }
    public String getAdjustmentNote() { return adjustmentNote; }
    public int getRank() { return rank; }
    public boolean isRanked() { return rank > 0; }
    public int totalCount() { return matches.stream().mapToInt(KeywordMatch::count).sum(); }
}
