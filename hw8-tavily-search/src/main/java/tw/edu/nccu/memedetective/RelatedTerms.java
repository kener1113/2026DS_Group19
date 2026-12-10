package tw.edu.nccu.memedetective;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.ui.Model;
import tw.edu.nccu.memedetective.image.Evidence;
import tw.edu.nccu.memedetective.image.ImageCandidate;
import tw.edu.nccu.memedetective.image.ImageRanking;
import tw.edu.nccu.memedetective.image.ImageSearchResult;
import tw.edu.nccu.memedetective.image.QueryExpander;
import tw.edu.nccu.memedetective.image.QueryTerm;
import tw.edu.nccu.memedetective.image.RankedImage;
import tw.edu.nccu.memedetective.ranking.Keyword;
import tw.edu.nccu.memedetective.ranking.KeywordCounter;
import tw.edu.nccu.memedetective.ranking.PageNode;
import tw.edu.nccu.memedetective.ranking.PageTree;
import tw.edu.nccu.memedetective.ranking.QueryTerms;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.Doc;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.RelatedTerm;
import tw.edu.nccu.memedetective.ranking.SiteExplorer;
import tw.edu.nccu.memedetective.ranking.SitePolicy;

/**
 * Stage 4 與內嵌相關搜尋推導：
 * 把排名／搜尋結果切成「前段」與「其餘」，零額外 API 呼叫推導相關關鍵字與延伸搜尋，
 * 並分組為可穿插於每幾項搜尋結果下方的不重複推薦列（{@code relatedBands}）。
 */
final class RelatedTerms {
    static final int LIMIT = 8;
    static final int TOP_PAGES = 3;
    static final int TOP_SITES = 2;
    static final int BAND_SIZE = 4;
    static final int IMAGE_INLINE_STEP = 6;
    static final int SEARCH_INLINE_STEP = 4;
    static final int PAGE_INLINE_STEP = 4;
    static final int SITE_INLINE_STEP = 2;

    /** 單一可點擊的相關搜尋建議：顯示文字、送出查詢字串、簡短來源標記。 */
    public record RelatedSearch(String label, String query, String meta) {}

    /** 本機設定的固定相關搜尋（由 {@link LocalMemeLibrary} 讀 local-memes/related.txt 提供），排在自動推導的相關搜尋前面。 */
    static volatile java.util.function.Function<String, List<String>> curated = q -> List.of();

    static List<RelatedSearch> curatedFor(String query) {
        List<RelatedSearch> out = new ArrayList<>();
        try {
            for (String term : curated.apply(query)) {
                if (term != null && !term.isBlank() && term.length() <= 300) out.add(new RelatedSearch(term, term, "本機相關搜尋"));
            }
        } catch (RuntimeException e) {
            return List.of();
        }
        return out;
    }

    private static final List<String> ZH_IMAGE_REFINEMENTS = List.of("原圖", "梗圖", "貼圖", "表情包", "模板", "出處");
    private static final List<String> EN_IMAGE_REFINEMENTS = List.of("template", "original", "blank", "reaction", "meme", "origin");
    private static final List<String> ZH_WEB_REFINEMENTS = List.of("梗圖", "出處", "意思", "由來", "原圖", "懶人包");
    private static final List<String> EN_WEB_REFINEMENTS = List.of("meme", "origin", "meaning", "template", "examples", "explained");

    private RelatedTerms() {}

    /** Page Ranking：前 3 個「不同網站」的有分數網頁為前段，其餘成功網頁為對照。 */
    static void fromPages(Model model, String query, List<Keyword> keywords, List<PageNode> ranked) {
        List<Doc> top = new ArrayList<>(), rest = new ArrayList<>();
        Set<String> topHosts = new HashSet<>();
        for (PageNode p : ranked) {
            if (!p.isRanked()) continue;
            String host = String.valueOf(SiteExplorer.hostOf(p.getUrl()));
            if (topHosts.size() < TOP_PAGES && p.getScore() > 0 && topHosts.add(host)) top.add(new Doc(host, p.text()));
            else rest.add(new Doc(host, p.text()));
        }
        add(model, query, keywords, top, rest, "前 " + top.size() + " 個不同網站的最高分網頁", PAGE_INLINE_STEP, 2);
    }

    /** Site Ranking：前 2 名網站的首頁與相關子頁為前段，其他網站的成功網頁為對照。 */
    static void fromSites(Model model, String query, List<Keyword> keywords, List<PageTree> trees) {
        List<Doc> top = new ArrayList<>(), rest = new ArrayList<>();
        int sites = 0;
        for (PageTree t : trees) {
            if (!t.isScored()) continue;
            boolean isTop = sites++ < TOP_SITES;
            for (PageNode p : t.getBfsOrder()) {
                if (p.getFetchStatus() != tw.edu.nccu.memedetective.ranking.FetchStatus.OK) continue;
                if (isTop && (p == t.getRoot() || t.isRelatedChild(p))) top.add(new Doc(t.getHost(), p.text()));
                else if (!isTop) rest.add(new Doc(t.getHost(), p.text()));
            }
        }
        add(model, query, keywords, top, rest, "前 " + Math.min(sites, TOP_SITES) + " 名網站的 " + top.size() + " 個網頁", SITE_INLINE_STEP, 2);
    }

    /** 主搜尋（/search）：從 Tavily 網頁標題與摘要推導相關搜尋，每 4 筆結果下方顯示一組（最多 2 組）。 */
    static void fromSearch(Model model, String query, List<TavilySearchService.Result> results) {
        if (query == null || query.isBlank() || results == null || results.isEmpty()) {
            model.addAttribute("relatedBands", List.of());
            model.addAttribute("relatedBandStep", SEARCH_INLINE_STEP);
            return;
        }
        List<Doc> top = new ArrayList<>(), rest = new ArrayList<>();
        Set<String> allHosts = new HashSet<>();
        for (TavilySearchService.Result r : results) {
            String host = hostOrFallback(r.url(), "result");
            allHosts.add(host);
        }
        int topHostLimit = allHosts.size() >= 4 ? Math.max(2, (allHosts.size() + 1) / 2) : allHosts.size();
        Set<String> topHosts = new HashSet<>();
        for (TavilySearchService.Result r : results) {
            String host = hostOrFallback(r.url(), "result");
            String text = (r.title() == null ? "" : r.title()) + " " + (r.content() == null ? "" : r.content());
            if (topHosts.size() < topHostLimit && topHosts.add(host)) top.add(new Doc(host, text));
            else if (topHosts.contains(host)) top.add(new Doc(host, text));
            else rest.add(new Doc(host, text));
        }
        List<String> queryTerms = collectQueryTerms(query);
        List<RelatedTerm> extracted = RelatedTermExtractor.extract(top, rest, queryTerms, BAND_SIZE * 2);
        List<RelatedSearch> suggestions = buildSuggestions(query, extracted, false, BAND_SIZE * 2);
        model.addAttribute("relatedBands", chunkBands(suggestions, BAND_SIZE, 2));
        model.addAttribute("relatedBandStep", SEARCH_INLINE_STEP);
    }

    /** 圖片搜尋（/images）：從重排或原始圖片候選的標題／描述／alt／檔名推導相關搜尋，每 6 張圖下方顯示一組（最多 3 組）。 */
    static void fromImages(Model model, String query, ImageSearchResult result, ImageRanking ranking) {
        if (query == null || query.isBlank() || result == null || result.candidates().isEmpty()) {
            model.addAttribute("relatedBands", List.of());
            model.addAttribute("relatedBandStep", IMAGE_INLINE_STEP);
            return;
        }
        List<Doc> top = new ArrayList<>(), rest = new ArrayList<>();
        Set<String> topHosts = new HashSet<>();
        final int topHostLimit = 8;
        if (ranking != null && !ranking.images().isEmpty()) {
            for (RankedImage ri : ranking.images()) {
                ImageCandidate c = ri.candidate();
                String host = hostOrFallback(c.hasSource() ? c.sourcePageUrl() : c.imageUrl(), "img");
                StringBuilder sb = new StringBuilder();
                for (Evidence e : ri.evidence()) {
                    if (e.present() && !e.text().isBlank()) sb.append(e.text()).append(' ');
                }
                if (sb.isEmpty() && !c.apiDescription().isBlank()) sb.append(c.apiDescription());
                if (sb.isEmpty()) continue;
                Doc doc = new Doc(host, sb.toString());
                if ((topHosts.size() < topHostLimit && topHosts.add(host)) || topHosts.contains(host)) top.add(doc);
                else rest.add(doc);
            }
        } else {
            for (ImageCandidate c : result.candidates()) {
                String host = hostOrFallback(c.hasSource() ? c.sourcePageUrl() : c.imageUrl(), "img");
                String text = (c.sourceTitle() == null ? "" : c.sourceTitle()) + " "
                        + (c.apiDescription() == null ? "" : c.apiDescription());
                if (text.isBlank()) continue;
                Doc doc = new Doc(host, text);
                if ((topHosts.size() < topHostLimit && topHosts.add(host)) || topHosts.contains(host)) top.add(doc);
                else rest.add(doc);
            }
        }
        List<String> queryTerms = collectQueryTerms(query);
        List<RelatedTerm> extracted = RelatedTermExtractor.extract(top, rest, queryTerms, BAND_SIZE * 3);
        List<RelatedSearch> suggestions = buildSuggestions(query, extracted, true, BAND_SIZE * 3);
        model.addAttribute("relatedBands", chunkBands(suggestions, BAND_SIZE, 3));
        model.addAttribute("relatedBandStep", IMAGE_INLINE_STEP);
    }

    private static void add(Model model, String query, List<Keyword> keywords, List<Doc> top, List<Doc> rest,
                            String from, int inlineStep, int maxBands) {
        List<String> queryTerms = new ArrayList<>(keywords.stream().map(Keyword::term).toList());
        queryTerms.addAll(List.of(query.split("\\s+")));
        List<RelatedTerm> related = RelatedTermExtractor.extract(top, rest, queryTerms, LIMIT);
        String base = query.isBlank() ? keywords.stream().map(Keyword::term).collect(Collectors.joining(" ")) : query;
        model.addAttribute("related", related);
        model.addAttribute("relatedFrom", from + "，對照其餘 " + rest.size() + " 個網頁（以網站為單位計數）");
        model.addAttribute("relatedBase", base);
        if (!related.isEmpty()) {
            model.addAttribute("expandedQuery", base + " " + related.stream().limit(2).map(RelatedTerm::term).collect(Collectors.joining(" ")));
        }
        List<RelatedSearch> inlineItems = new ArrayList<>(curatedFor(base));
        for (RelatedTerm rt : related) {
            String fullQuery = (base + " " + rt.term()).strip();
            if (fullQuery.length() <= 300) {
                inlineItems.add(new RelatedSearch(fullQuery, fullQuery, rt.topDf() + " 站共現"));
            }
        }
        model.addAttribute("relatedBands", chunkBands(inlineItems, BAND_SIZE, maxBands));
        model.addAttribute("relatedBandStep", inlineStep);
    }

    private static List<String> collectQueryTerms(String query) {
        List<String> out = new ArrayList<>();
        out.addAll(QueryTerms.keywordsFromQuery(query));
        String translated = QueryTerms.toSearchQuery(query);
        if (!translated.equals(query)) out.addAll(List.of(translated.split("\\s+")));
        out.addAll(List.of(query.split("\\s+")));
        return out;
    }

    private static List<RelatedSearch> buildSuggestions(String query, List<RelatedTerm> extracted,
                                                        boolean imageMode, int maxItems) {
        String base = query.strip();
        String normBase = KeywordCounter.normalize(base);
        Map<String, RelatedSearch> unique = new LinkedHashMap<>();

        // 0. 本機設定的固定相關搜尋（例如人名的暱稱、別稱）最優先
        for (RelatedSearch rs : curatedFor(base)) {
            if (unique.size() >= maxItems) break;
            addIfNew(unique, rs.label(), rs.query(), rs.meta());
        }

        // 1. 優先放入從目前結果共現推導出的 Stage 4 關聯詞
        for (RelatedTerm rt : extracted) {
            if (unique.size() >= maxItems) break;
            String candQuery = (base + " " + rt.term()).strip();
            addIfNew(unique, candQuery, candQuery, rt.topDf() + " 站共現");
        }

        // 2. 補充概念擴充詞與跨語系別名（例如 this is fine -> dog / fire、白貓 -> white cat）
        List<QueryTerm> expanded = QueryExpander.expand(base);
        for (QueryTerm qt : expanded) {
            if (unique.size() >= maxItems) break;
            if (qt.isExpansion() && !normBase.contains(KeywordCounter.normalize(qt.term()))) {
                String candQuery = (base + " " + qt.term()).strip();
                addIfNew(unique, candQuery, candQuery, "關聯概念");
            }
        }
        for (QueryTerm qt : expanded) {
            if (unique.size() >= maxItems) break;
            for (String v : qt.variants()) {
                if (unique.size() >= maxItems) break;
                String nv = KeywordCounter.normalize(v);
                if (nv.isEmpty() || normBase.contains(nv)) continue;
                String candQuery = (base + " " + v).strip();
                addIfNew(unique, candQuery, candQuery, "跨語別名");
                break;
            }
        }

        // 3. 最後以不重複的語系延伸詞補滿（確保小結果集或純符號查詢也能提供實用延伸閱讀）
        boolean zh = SitePolicy.HAS_HAN.matcher(QueryTerms.toSearchQuery(base)).find();
        List<String> refinements = imageMode
                ? (zh ? ZH_IMAGE_REFINEMENTS : EN_IMAGE_REFINEMENTS)
                : (zh ? ZH_WEB_REFINEMENTS : EN_WEB_REFINEMENTS);
        for (String suffix : refinements) {
            if (unique.size() >= maxItems) break;
            if (normBase.contains(KeywordCounter.normalize(suffix))) continue;
            String candQuery = (base + " " + suffix).strip();
            addIfNew(unique, candQuery, candQuery, "延伸搜尋");
        }
        return List.copyOf(unique.values());
    }

    private static void addIfNew(Map<String, RelatedSearch> unique, String label, String query, String meta) {
        if (query == null || query.isBlank() || query.length() > 300) return;
        String key = KeywordCounter.normalize(query).toLowerCase(Locale.ROOT);
        unique.putIfAbsent(key, new RelatedSearch(label, query, meta));
    }

    static List<List<RelatedSearch>> chunkBands(List<RelatedSearch> items, int perBand, int maxBands) {
        if (items == null || items.isEmpty() || perBand <= 0 || maxBands <= 0) return List.of();
        List<List<RelatedSearch>> bands = new ArrayList<>();
        for (int i = 0; i < items.size() && bands.size() < maxBands; i += perBand) {
            bands.add(List.copyOf(items.subList(i, Math.min(i + perBand, items.size()))));
        }
        return List.copyOf(bands);
    }

    private static String hostOrFallback(String url, String fallback) {
        String host = SiteExplorer.hostOf(url);
        return (host == null || host.isBlank()) ? fallback : host;
    }
}
