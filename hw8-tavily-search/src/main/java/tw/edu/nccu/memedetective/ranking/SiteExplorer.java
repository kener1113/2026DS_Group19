package tw.edu.nccu.memedetective.ranking;

import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Stage 2：從一個起始網址出發，以 BFS 探索同一個 host 的子網頁，建立 {@link PageTree} 並計算 SiteScore。
 *
 * <ul>
 *   <li>{@code ArrayDeque} 當 Queue 做逐層 BFS；{@code HashSet} 記錄已排入的網址，避免重複訪問與迴圈。</li>
 *   <li>限制：同 host、深度 ≤ maxDepth、每站 ≤ maxPages 頁、每頁最多取 maxLinksPerPage 個新連結。</li>
 *   <li>遵守 robots.txt；被禁止的網址保留在樹上並標記，不抓取、不計分。</li>
 *   <li>所有截斷（深度、頁數、連結數）都寫進 {@link PageTree#getNotes()}，不宣稱涵蓋整個網站。</li>
 * </ul>
 */
@Service
public class SiteExplorer {
    public record Limits(int maxDepth, int maxPages, int maxLinksPerPage, long maxDurationMillis) {
        public static final long DEFAULT_MAX_DURATION_MS = 15_000L;
        public static final Limits DEFAULT = new Limits(2, 12, 10, DEFAULT_MAX_DURATION_MS);

        public Limits(int maxDepth, int maxPages, int maxLinksPerPage) {
            this(maxDepth, maxPages, maxLinksPerPage, DEFAULT_MAX_DURATION_MS);
        }
    }

    private static final Pattern NON_HTML = Pattern.compile(
            "(?i).*\\.(jpe?g|png|gif|webp|svg|ico|bmp|mp4|webm|mp3|pdf|zip|gz|css|js|json|xml|rss)$");
    private static final Pattern BOILERPLATE_PATH = Pattern.compile(
            "(?i)^/(login|logout|signin|sign-in|signup|sign-up|register|privacy|terms|tos|about|contact|cookie|cookies|account|settings|help|faq|nav-?\\d*)(/|$)");

    private static final int PARALLEL_BATCH_SIZE = 4;

    private final HtmlHandler html;
    private final ExecutorService crawlExecutor;
    private final ExecutorService sitePageExecutor;
    private final int maxBatchConcurrency;

    public SiteExplorer(HtmlHandler html) {
        this(html, BackendExecutors.shared(), 1);
    }

    @Autowired
    public SiteExplorer(HtmlHandler html, BackendExecutors executors) {
        this(html, executors, PARALLEL_BATCH_SIZE);
    }

    SiteExplorer(HtmlHandler html, BackendExecutors executors, int maxBatchConcurrency) {
        this.html = html;
        this.crawlExecutor = executors.crawlExecutor();
        this.sitePageExecutor = executors.sitePageExecutor();
        this.maxBatchConcurrency = Math.max(1, maxBatchConcurrency);
    }

    public PageTree explore(String startUrl, List<Keyword> keywords, Limits limits) {
        PageNode root = new PageNode(startUrl.strip(), 1, 0, null);
        PageTree tree = new PageTree(root);
        Set<String> visited = new HashSet<>();
        Set<String> fetchedFinal = new HashSet<>();
        visited.add(normalize(startUrl.strip()));

        RobotsRules robots = RobotsRules.allowAll();
        String host = null;
        Queue<PageNode> queue = new ArrayDeque<>();
        queue.add(root);
        int created = 1;
        int skippedByDepth = 0;
        int skippedByPageLimit = 0;
        int skippedByLinkLimit = 0;
        int skippedByTimeout = 0;
        long deadlineNanos = limits.maxDurationMillis() > 0
                ? System.nanoTime() + limits.maxDurationMillis() * 1_000_000L : Long.MAX_VALUE;

        while (!queue.isEmpty()) {
            // 1. 取出同一層的一批節點（maxBatchConcurrency = 1 時等同嚴格單頁循序 BFS）
            int batchDepth = queue.peek().getDepth();
            List<PageNode> batch = new ArrayList<>();
            while (!queue.isEmpty() && queue.peek().getDepth() == batchDepth && batch.size() < maxBatchConcurrency) {
                batch.add(queue.poll());
                if (batchDepth == 0) break; // 根節點單獨先跑以取得 host 與 robots.txt
            }

            // 2. 先過濾逾時、不合法網址與 robots.txt 禁止頁，收集實際需要抓取的節點
            List<PageNode> toFetch = new ArrayList<>();
            Future<String> robotsFuture = null;
            for (PageNode node : batch) {
                if (node != root && System.nanoTime() > deadlineNanos) {
                    node.applyFetch(FetchedPage.failure(node.getUrl(), FetchStatus.TIMEOUT, 0, "超過單站探索時間上限"));
                    tree.addVisited(node);
                    skippedByTimeout++;
                    continue;
                }
                URI uri;
                try {
                    uri = URI.create(node.getUrl());
                } catch (IllegalArgumentException e) {
                    node.applyFetch(FetchedPage.failure(node.getUrl(), FetchStatus.INVALID_URL, 0, "無法解析網址"));
                    tree.addVisited(node);
                    continue;
                }
                if (node == root && HtmlHandler.isHttpUrl(uri)) {
                    // robots.txt 與首頁同時抓取，直接省去一次序列往返時間
                    URI rootUri = uri;
                    robotsFuture = sitePageExecutor.submit(() -> html.fetchRobotsTxt(rootUri));
                }
                if (node != root && !robots.allows(uri)) {
                    node.applyFetch(FetchedPage.failure(node.getUrl(), FetchStatus.ROBOTS_DISALLOWED, 0, ""));
                    tree.addVisited(node);
                    continue;
                }
                toFetch.add(node);
            }

            // 3. 執行抓取（單頁直接抓，多頁則平行抓並依原本 BFS 順序回收結果）
            List<FetchedPage> fetchedPages = new ArrayList<>(toFetch.size());
            if (toFetch.size() == 1) {
                fetchedPages.add(html.fetch(toFetch.get(0).getUrl()));
            } else if (toFetch.size() > 1) {
                List<Future<FetchedPage>> futures = new ArrayList<>(toFetch.size());
                for (PageNode n : toFetch) {
                    futures.add(sitePageExecutor.submit(() -> html.fetch(n.getUrl())));
                }
                for (int i = 0; i < toFetch.size(); i++) {
                    PageNode n = toFetch.get(i);
                    long remMs = limits.maxDurationMillis() > 0
                            ? Math.max(0L, (deadlineNanos - System.nanoTime()) / 1_000_000L)
                            : 15_000L;
                    try {
                        fetchedPages.add(futures.get(i).get(remMs, java.util.concurrent.TimeUnit.MILLISECONDS));
                    } catch (java.util.concurrent.TimeoutException e) {
                        futures.get(i).cancel(true);
                        fetchedPages.add(FetchedPage.failure(n.getUrl(), FetchStatus.TIMEOUT, 0, "超過單站探索時間上限"));
                        skippedByTimeout++;
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        for (int j = i + 1; j < futures.size(); j++) futures.get(j).cancel(true);
                        fetchedPages.add(FetchedPage.failure(n.getUrl(), FetchStatus.NETWORK_ERROR, 0, "抓取被中斷"));
                    } catch (Exception e) {
                        fetchedPages.add(FetchedPage.failure(n.getUrl(), FetchStatus.NETWORK_ERROR, 0, "抓取發生錯誤"));
                    }
                }
            }

            if (robotsFuture != null) {
                String robotsTxt = null;
                try {
                    robotsTxt = robotsFuture.get(3_500L, java.util.concurrent.TimeUnit.MILLISECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    robotsFuture.cancel(true);
                } catch (Exception e) {
                    robotsFuture.cancel(true);
                }
                robots = RobotsRules.parse(robotsTxt);
                tree.addNote(robotsTxt == null ? "沒有取得 robots.txt（不存在或無法讀取），視為允許" : "已讀取並遵守 robots.txt");
            }

            // 4. 嚴格依照原 BFS 順序套用結果與展開子連結，確保探索樹與分數完全確定
            for (int i = 0; i < toFetch.size(); i++) {
                PageNode node = toFetch.get(i);
                FetchedPage page = fetchedPages.get(i);
                if (page.ok() && !fetchedFinal.add(normalize(page.finalUrl()))) {
                    page = FetchedPage.failure(node.getUrl(), FetchStatus.DUPLICATE, page.httpStatus(), page.finalUrl());
                }
                node.applyFetch(page);
                tree.addVisited(node);
                if (!page.ok()) continue;
                node.applyMatches(RankingEngine.countAll(page.text(), keywords));

                if (node == root) {
                    host = hostOf(page.finalUrl());
                    tree.setHost(host == null ? "" : host);
                    visited.add(normalize(page.finalUrl()));
                }
                List<String> candidates = new ArrayList<>();
                Set<String> candidateKeys = new HashSet<>();
                for (String raw : page.links()) {
                    int hash = raw.indexOf('#');
                    String link = hash >= 0 ? raw.substring(0, hash) : raw;
                    if (!sameHost(link, host) || NON_HTML.matcher(pathOf(link)).matches()) continue;
                    String key = normalize(link);
                    if (visited.contains(key) || !candidateKeys.add(key)) continue;
                    candidates.add(link);
                }
                if (candidates.isEmpty()) continue;
                if (node.getDepth() >= limits.maxDepth()) {
                    skippedByDepth += candidates.size();
                    continue;
                }
                // 穩定排序：路徑含查詢關鍵字（0）→ 一般正文頁（1）→ 登入／條款／導覽列樣板頁（2），同優先級維持原本出現順序
                candidates.sort(Comparator.comparingInt(link -> linkPriority(link, keywords)));
                int taken = 0;
                for (String link : candidates) {
                    if (taken >= limits.maxLinksPerPage()) {
                        skippedByLinkLimit++;
                        continue;
                    }
                    if (created >= limits.maxPages()) {
                        skippedByPageLimit++;
                        continue;
                    }
                    PageNode child = new PageNode(link, ++created, node.getDepth() + 1, node);
                    node.addChild(child);
                    visited.add(normalize(link));
                    queue.add(child);
                    taken++;
                }
            }
        }
        if (skippedByDepth > 0) tree.addNote("達到深度上限 " + limits.maxDepth() + "，未展開 " + skippedByDepth + " 個同站連結");
        if (skippedByLinkLimit > 0) tree.addNote("每頁最多 " + limits.maxLinksPerPage() + " 個新連結，略過 " + skippedByLinkLimit + " 個");
        if (skippedByPageLimit > 0) tree.addNote("達到每站 " + limits.maxPages() + " 頁上限，略過 " + skippedByPageLimit + " 個連結");
        if (skippedByTimeout > 0) tree.addNote("達到單站探索時間上限（" + Math.max(1, Math.round(limits.maxDurationMillis() / 1000.0)) + " 秒），略過 " + skippedByTimeout + " 頁");
        tree.computeSiteScore(PageTree.DEFAULT_ALPHA, PageTree.DEFAULT_TOP_N);
        return tree;
    }

    /** 對多個網站分別探索，依 SiteScore 排名；根頁失敗的網站排在最後、不給名次。 */
    public List<PageTree> rankSites(List<String> startUrls, List<Keyword> keywords, Limits limits) {
        return rankSites(startUrls, keywords, limits, false);
    }

    public List<PageTree> rankSites(List<String> startUrls, List<Keyword> keywords, Limits limits, boolean memeFirst) {
        List<String> unique = startUrls.stream().map(String::strip).filter(s -> !s.isEmpty()).distinct().toList();
        if (unique.isEmpty()) throw new IllegalArgumentException("請至少輸入一個網站起始網址");
        if (unique.size() > 5) throw new IllegalArgumentException("網站最多 5 個（每站最多抓 " + limits.maxPages() + " 頁）");
        if (keywords.isEmpty()) throw new IllegalArgumentException("請至少輸入一個關鍵字");
        // 各網站互不相干，共用有界執行緒池平行探索（每站內部仍是單執行緒 BFS）；結果依輸入順序收集，排序時同分保留輸入順序。
        List<PageTree> trees = new ArrayList<>(unique.size());
        List<Future<PageTree>> futures = new ArrayList<>(unique.size());
        for (String u : unique) futures.add(crawlExecutor.submit(() -> explore(u, keywords, limits)));
        for (int i = 0; i < unique.size(); i++) {
            try {
                trees.add(futures.get(i).get());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                for (int j = i + 1; j < futures.size(); j++) futures.get(j).cancel(true);
                throw new IllegalStateException("探索被中斷", e);
            } catch (java.util.concurrent.ExecutionException e) {
                // 單一網站發生未預期錯誤時隔離處理，不影響其他網站的探索結果
                PageNode failedRoot = new PageNode(unique.get(i), 1, 0, null);
                failedRoot.applyFetch(FetchedPage.failure(unique.get(i), FetchStatus.NETWORK_ERROR, 0, "探索時發生未預期錯誤"));
                PageTree failedTree = new PageTree(failedRoot);
                failedTree.addVisited(failedRoot);
                failedTree.computeSiteScore(PageTree.DEFAULT_ALPHA, PageTree.DEFAULT_TOP_N);
                trees.add(failedTree);
            }
        }
        List<PageTree> scored = new ArrayList<>(trees.stream().filter(PageTree::hasSiteScore).toList());
        if (memeFirst) scored.forEach(PageTree::applyMemeFirstPolicy);
        scored.sort(Comparator.comparingDouble(PageTree::getSiteScore).reversed());
        int r = 1;
        for (PageTree t : scored) t.setRank(r++);
        List<PageTree> out = new ArrayList<>(scored);
        trees.stream().filter(t -> !t.hasSiteScore()).forEach(out::add);
        return out;
    }

    /** 去重用的網址鍵：scheme 與 host 小寫、去掉預設 port、#fragment 與結尾斜線。 */
    public static String normalize(String url) {
        try {
            URI u = URI.create(url);
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            int port = u.getPort();
            boolean defaultPort = port == -1 || (scheme.equals("http") && port == 80) || (scheme.equals("https") && port == 443);
            String path = u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath();
            if (path.length() > 1 && path.endsWith("/")) path = path.substring(0, path.length() - 1);
            String query = u.getRawQuery() == null ? "" : "?" + u.getRawQuery();
            return scheme + "://" + host + (defaultPort ? "" : ":" + port) + path + query;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }

    public static String hostOf(String url) {
        try {
            String h = URI.create(url).getHost();
            return h == null ? null : h.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String pathOf(String url) {
        try {
            String p = URI.create(url).getPath();
            return p == null ? "" : p;
        } catch (IllegalArgumentException e) {
            return "";
        }
    }

    private static boolean sameHost(String url, String host) {
        return host != null && host.equals(hostOf(url));
    }

    private static int linkPriority(String link, List<Keyword> keywords) {
        String path = pathOf(link).toLowerCase(Locale.ROOT);
        if (BOILERPLATE_PATH.matcher(path).find()) return 2;
        String decoded = path;
        try {
            decoded = java.net.URLDecoder.decode(path, java.nio.charset.StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException ignored) {
            // keep raw path
        }
        for (Keyword k : keywords) {
            String t = KeywordCounter.normalize(k.term());
            if (t.length() >= 2 && decoded.contains(t)) return 0;
        }
        return 1;
    }
}
