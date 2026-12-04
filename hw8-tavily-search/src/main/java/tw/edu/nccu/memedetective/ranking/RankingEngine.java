package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.springframework.stereotype.Service;

/**
 * Stage 0/1：對多個真實網頁做 Keyword Counting 與 Page Ranking。
 *
 * <p>PageScore(p) = Σ count(k,p) × weight(k)。
 * 排名用 PriorityQueue（max-heap）依分數由高到低取出；同分時保留輸入順序（例如 Tavily 原始順位）。
 * 抓取失敗的網頁不參與排名（rank = 0），但保留在結果中並顯示失敗原因。
 */
@Service
public class RankingEngine {
    public static final int MAX_URLS = 10;
    private static final int FETCH_THREADS = 4;

    static final Comparator<PageNode> BY_SCORE_THEN_INPUT =
            Comparator.comparingDouble(PageNode::getScore).reversed()
                    .thenComparingInt(PageNode::getInputOrder);

    private final HtmlHandler html;

    public RankingEngine(HtmlHandler html) {
        this.html = html;
    }

    public List<PageNode> rankPages(List<String> urls, List<Keyword> keywords) {
        return rankPages(urls, keywords, false);
    }

    public List<PageNode> rankPages(List<String> urls, List<Keyword> keywords, boolean memeFirst) {
        List<String> unique = new ArrayList<>(new LinkedHashSet<>(urls.stream().map(String::strip).filter(u -> !u.isEmpty()).toList()));
        if (unique.isEmpty()) throw new IllegalArgumentException("請至少輸入一個網址");
        if (unique.size() > MAX_URLS) throw new IllegalArgumentException("網址最多 " + MAX_URLS + " 個");
        if (keywords.isEmpty()) throw new IllegalArgumentException("請至少輸入一個關鍵字");

        List<FetchedPage> pages = fetchAll(unique);
        List<PageNode> nodes = new ArrayList<>();
        for (int i = 0; i < unique.size(); i++) {
            PageNode node = new PageNode(unique.get(i), i + 1, 0, null);
            FetchedPage page = pages.get(i);
            node.applyFetch(page);
            if (page.ok()) {
                node.applyMatches(countAll(page.text(), keywords));
                if (memeFirst && node.getScore() > 0) applyMemeFirstPolicy(node, keywords.size());
            }
            nodes.add(node);
        }
        return rank(nodes);
    }

    /** 梗圖優先模式：防止字典／維基／翻譯／小說／新聞長文刷分，並給予梗圖站與梗圖特徵正向加權。 */
    static void applyMemeFirstPolicy(PageNode node, int keywordCount) {
        String memeReason = SitePolicy.memePageReason(node.getUrl(), node.getTitle());
        if (keywordCount >= 2) {
            long hit = node.getMatches().stream().filter(m -> m.count() > 0).count();
            if (hit > 0 && hit < keywordCount) {
                double cov = 0.25 + 0.75 * hit / keywordCount;
                node.applyScoreMultiplier(cov, "只命中 " + hit + "/" + keywordCount + " 詞 ×" + String.format(java.util.Locale.ROOT, "%.2f", cov));
            }
        }
        // 非梗圖長文若靠單詞大量重複刷出高分（> 5），對超出部分做對數壓縮，避免長文輾壓短文本梗圖頁
        if (memeReason.isEmpty() && node.getScore() > 5.0) {
            double raw = node.getScore();
            double compressed = 5.0 + Math.log1p(raw - 5.0) * 2.0;
            double factor = compressed / raw;
            node.applyScoreMultiplier(factor, "非梗圖長文頻次壓縮 ×" + String.format(java.util.Locale.ROOT, "%.2f", factor));
        }
        SitePolicy.Penalty penalty = SitePolicy.nonMemePagePenalty(node.getUrl(), node.getTitle());
        if (penalty.applied()) {
            node.applyScoreMultiplier(penalty.factor(), penalty.reason() + " ×" + penalty.factor());
        } else if (!memeReason.isEmpty()) {
            node.applyScoreMultiplier(SitePolicy.PAGE_MEME_BOOST, memeReason + " ×" + SitePolicy.PAGE_MEME_BOOST);
        }
    }

    /** 對已取得的文字計數；與網路無關，可單獨測試。 */
    public static List<KeywordMatch> countAll(String text, List<Keyword> keywords) {
        String normalized = KeywordCounter.normalize(text);
        List<KeywordMatch> matches = new ArrayList<>();
        for (Keyword k : keywords) matches.add(new KeywordMatch(k, KeywordCounter.countNormalized(normalized, k.term())));
        return matches;
    }

    /** 成功的網頁依分數排序並給 rank 1..n，失敗的接在後面（rank 0，維持輸入順序）。 */
    static List<PageNode> rank(List<PageNode> nodes) {
        PriorityQueue<PageNode> heap = new PriorityQueue<>(BY_SCORE_THEN_INPUT);
        List<PageNode> failed = new ArrayList<>();
        for (PageNode n : nodes) {
            if (n.getFetchStatus() == FetchStatus.OK) heap.add(n);
            else failed.add(n);
        }
        List<PageNode> ranked = new ArrayList<>(nodes.size());
        int r = 1;
        while (!heap.isEmpty()) {
            PageNode n = heap.poll();
            n.setRank(r++);
            ranked.add(n);
        }
        ranked.addAll(failed);
        return ranked;
    }

    private List<FetchedPage> fetchAll(List<String> urls) {
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(FETCH_THREADS, urls.size()));
        try {
            List<Future<FetchedPage>> futures = new ArrayList<>();
            for (String u : urls) futures.add(pool.submit(() -> html.fetch(u)));
            List<FetchedPage> out = new ArrayList<>();
            for (int i = 0; i < urls.size(); i++) {
                try {
                    out.add(futures.get(i).get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    out.add(FetchedPage.failure(urls.get(i), FetchStatus.NETWORK_ERROR, 0, "抓取被中斷"));
                } catch (Exception e) {
                    out.add(FetchedPage.failure(urls.get(i), FetchStatus.NETWORK_ERROR, 0, "抓取發生錯誤"));
                }
            }
            return out;
        } finally {
            pool.shutdownNow();
        }
    }
}
