package tw.edu.nccu.memedetective;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.ui.Model;
import tw.edu.nccu.memedetective.ranking.Keyword;
import tw.edu.nccu.memedetective.ranking.PageNode;
import tw.edu.nccu.memedetective.ranking.PageTree;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.Doc;
import tw.edu.nccu.memedetective.ranking.RelatedTermExtractor.RelatedTerm;
import tw.edu.nccu.memedetective.ranking.SiteExplorer;

/** Stage 4：把排名結果切成「前段」與「其餘」，推導相關關鍵字並放進頁面。 */
final class RelatedTerms {
    static final int LIMIT = 8;
    static final int TOP_PAGES = 3;
    static final int TOP_SITES = 2;

    private RelatedTerms() {}

    /** Page Ranking：前 3 個「不同網站」的有分數網頁為前段，其餘成功網頁為對照。 */
    static void fromPages(Model model, String query, List<Keyword> keywords, List<PageNode> ranked) {
        List<Doc> top = new ArrayList<>(), rest = new ArrayList<>();
        java.util.Set<String> topHosts = new java.util.HashSet<>();
        for (PageNode p : ranked) {
            if (!p.isRanked()) continue;
            String host = String.valueOf(SiteExplorer.hostOf(p.getUrl()));
            if (topHosts.size() < TOP_PAGES && p.getScore() > 0 && topHosts.add(host)) top.add(new Doc(host, p.text()));
            else rest.add(new Doc(host, p.text()));
        }
        add(model, query, keywords, top, rest, "前 " + top.size() + " 個不同網站的最高分網頁");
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
        add(model, query, keywords, top, rest, "前 " + Math.min(sites, TOP_SITES) + " 名網站的 " + top.size() + " 個網頁");
    }

    private static void add(Model model, String query, List<Keyword> keywords, List<Doc> top, List<Doc> rest, String from) {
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
    }
}
