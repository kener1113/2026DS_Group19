package tw.edu.nccu.memedetective;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tw.edu.nccu.memedetective.ranking.Keyword;
import tw.edu.nccu.memedetective.ranking.KeywordParser;
import tw.edu.nccu.memedetective.ranking.PageTree;
import tw.edu.nccu.memedetective.ranking.QueryTerms;
import tw.edu.nccu.memedetective.ranking.SiteExplorer;
import tw.edu.nccu.memedetective.ranking.SitePolicy;

/**
 * Stage 2：輸入網站起始網址與關鍵字，BFS 探索子網頁並依 SiteScore 排名。
 * Stage 3：只輸入查詢時，取搜尋引擎（Tavily）結果的前 5 個不同網站，用同一套 SiteScore 重新排名，
 * 並列出搜尋引擎原本的名次以便比較。
 */
@Controller
public class SiteRankingController {
    public static final int MAX_SITES = 5;
    /** 網站排名最耗資源（每次最多抓 5 × 20 頁），同時最多跑 2 個，其餘等 5 秒仍排不到就請使用者稍後再試。 */
    static final int MAX_CONCURRENT = 2;
    private final java.util.concurrent.Semaphore slots = new java.util.concurrent.Semaphore(MAX_CONCURRENT, true);
    private final SiteExplorer explorer;
    private final TavilySearchService search;

    public SiteRankingController(SiteExplorer explorer, TavilySearchService search) {
        this.explorer = explorer;
        this.search = search;
    }

    /** 從搜尋結果挑出前 n 個不同 host 的網址；同一個 host 只留名次最前的那一筆，並優先略過已知反爬蟲／登入牆社群站。 */
    record Pick(List<String> urls, Map<String, Integer> apiRanks, List<String> skipped) {}

    static Pick pickSites(List<TavilySearchService.Result> results, int n) {
        return pickSites(results, n, true);
    }

    static Pick pickSites(List<TavilySearchService.Result> results, int n, boolean skipUncrawlable) {
        List<String> urls = new ArrayList<>();
        Map<String, Integer> ranks = new HashMap<>();
        List<String> skipped = new ArrayList<>();
        Set<String> hosts = new HashSet<>();
        record Deferred(String url, String host, int rank) {}
        List<Deferred> deferred = new ArrayList<>();
        int rank = 0;
        for (TavilySearchService.Result r : results) {
            rank++;
            String host = SiteExplorer.hostOf(r.url());
            if (host == null) continue;
            if (!hosts.add(host)) {
                skipped.add("#" + rank + " " + host + "（同網站已列入）");
                continue;
            }
            if (skipUncrawlable && SitePolicy.uncrawlableSocialHost(r.url()) != null) {
                deferred.add(new Deferred(r.url().strip(), host, rank));
                continue;
            }
            if (urls.size() >= n) {
                skipped.add("#" + rank + " " + host + "（超過 " + n + " 個網站上限）");
                continue;
            }
            urls.add(r.url().strip());
            ranks.put(r.url().strip(), rank);
        }
        // 可抓取網站不足 n 個時，才以登入牆社群站補齊，其餘透明列出略過原因
        for (Deferred d : deferred) {
            if (urls.size() < n) {
                urls.add(d.url());
                ranks.put(d.url(), d.rank());
            } else {
                skipped.add("#" + d.rank() + " " + d.host() + "（需登入／反爬蟲社群站，略過以免浪費名額）");
            }
        }
        return new Pick(urls, ranks, skipped);
    }

    @GetMapping("/sites")
    public String sites(@RequestParam(defaultValue = "") String q,
                        @RequestParam(defaultValue = "") String urls,
                        @RequestParam(defaultValue = "") String keywords,
                        @RequestParam(defaultValue = "true") String memeFirst,
                        Model model) {
        String query = QueryText.clean(q);
        boolean doMemeFirst = !"false".equalsIgnoreCase(memeFirst.strip());
        model.addAttribute("q", query);
        model.addAttribute("urls", urls);
        model.addAttribute("keywords", keywords);
        model.addAttribute("memeFirst", doMemeFirst);
        model.addAttribute("limits", SiteExplorer.Limits.DEFAULT);
        model.addAttribute("alpha", PageTree.DEFAULT_ALPHA);
        model.addAttribute("topN", PageTree.DEFAULT_TOP_N);
        if (urls.isBlank() && query.isEmpty()) return "sites";
        try {
            List<String> list;
            boolean applyMemeFirst = false;
            if (!urls.isBlank()) {
                list = Arrays.stream(urls.split("\\s+")).filter(s -> !s.isBlank()).toList();
                model.addAttribute("source", "手動輸入網址");
            } else {
                if (query.length() > 300) throw new IllegalArgumentException("關鍵字請勿超過 300 個字。");
                applyMemeFirst = doMemeFirst;
                QueryTerms.SymbolQuery sq = QueryTerms.translateSymbols(query);
                String searchQuery = sq.searchQuery();
                if (sq.translated(query)) {
                    model.addAttribute("emojiQuery", searchQuery);
                    model.addAttribute("symbolHintLabel", sq.hintLabel());
                }
                List<String> excludeDomains = List.copyOf(SitePolicy.UNCRAWLABLE_SOCIAL_HOSTS);
                List<TavilySearchService.Result> found = List.of();
                String memeQuery = doMemeFirst ? SitePolicy.memeQueryFor(query) : "";
                if (!memeQuery.isEmpty() && memeQuery.length() <= 300) {
                    try {
                        found = search.search(memeQuery, 15, excludeDomains);
                        if (found == null || found.isEmpty()) found = search.search(memeQuery);
                    } catch (TavilySearchService.SearchException e) {
                        if (!e.isRetryable()) throw e;
                        found = List.of();
                    }
                    if (found != null && !found.isEmpty()) model.addAttribute("memeQuery", memeQuery);
                }
                if (found == null || found.isEmpty()) {
                    try {
                        found = search.search(searchQuery, 15, excludeDomains);
                    } catch (TavilySearchService.SearchException e) {
                        if (!e.isRetryable()) throw e;
                        found = List.of();
                    }
                }
                if (found == null || found.isEmpty()) found = search.search(searchQuery);
                Pick pick = pickSites(found, MAX_SITES, true);
                if (pick.urls().isEmpty()) {
                    model.addAttribute("error", "搜尋引擎沒有回傳可探索的網址。");
                    return "sites";
                }
                list = pick.urls();
                model.addAttribute("apiRanks", pick.apiRanks());
                model.addAttribute("skipped", pick.skipped());
                Map<String, Integer> order = new HashMap<>();
                for (int i = 0; i < list.size(); i++) order.put(list.get(i), i + 1);
                model.addAttribute("pickOrder", order);
                model.addAttribute("source", "Tavily 搜尋「" + query + "」的前 " + list.size() + " 個不同網站");
            }
            List<Keyword> parsed = keywords.isBlank()
                    ? QueryTerms.autoKeywordsFromQuery(query, applyMemeFirst)
                    : KeywordParser.parse(keywords);
            List<PageTree> trees;
            if (!slots.tryAcquire(5, java.util.concurrent.TimeUnit.SECONDS)) {
                model.addAttribute("error", "目前有其他人正在跑網站排名，系統忙碌中，請稍後再試。");
                return "sites";
            }
            try {
                trees = explorer.rankSites(list, parsed, SiteExplorer.Limits.DEFAULT, applyMemeFirst);
            } finally {
                slots.release();
            }
            // 僅在使用者手動填寫 keywords 時回填正規化結果；留空自動拆詞時保持空白，避免下次改搜新 q 時沿用舊關鍵字
            if (!keywords.isBlank()) {
                model.addAttribute("keywords", parsed.stream()
                        .map(k -> k.term() + ":" + QueryTerms.formatWeight(k.weight())).collect(Collectors.joining(", ")));
            }
            model.addAttribute("parsedKeywords", parsed);
            model.addAttribute("trees", trees);
            RelatedTerms.fromSites(model, query, parsed, trees);
        } catch (IllegalArgumentException | TavilySearchService.SearchException e) {
            model.addAttribute("error", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            model.addAttribute("error", "請求被中斷，請重試。");
        }
        return "sites";
    }
}
