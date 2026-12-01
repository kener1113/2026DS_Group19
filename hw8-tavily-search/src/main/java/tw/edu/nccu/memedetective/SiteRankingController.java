package tw.edu.nccu.memedetective;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import tw.edu.nccu.memedetective.ranking.Keyword;
import tw.edu.nccu.memedetective.ranking.KeywordParser;
import tw.edu.nccu.memedetective.ranking.PageTree;
import tw.edu.nccu.memedetective.ranking.SiteExplorer;

/** Stage 2 頁面：輸入網站起始網址與關鍵字，BFS 探索子網頁並依 SiteScore 排名。 */
@Controller
public class SiteRankingController {
    private final SiteExplorer explorer;

    public SiteRankingController(SiteExplorer explorer) {
        this.explorer = explorer;
    }

    @GetMapping("/sites")
    public String sites(@RequestParam(defaultValue = "") String urls,
                        @RequestParam(defaultValue = "") String keywords,
                        Model model) {
        model.addAttribute("urls", urls);
        model.addAttribute("keywords", keywords);
        model.addAttribute("limits", SiteExplorer.Limits.DEFAULT);
        model.addAttribute("alpha", PageTree.DEFAULT_ALPHA);
        model.addAttribute("topN", PageTree.DEFAULT_TOP_N);
        if (urls.isBlank()) return "sites";
        try {
            List<Keyword> parsed = KeywordParser.parse(keywords);
            List<String> list = Arrays.stream(urls.split("\\s+")).filter(s -> !s.isBlank()).toList();
            List<PageTree> trees = explorer.rankSites(list, parsed, SiteExplorer.Limits.DEFAULT);
            model.addAttribute("keywords", parsed.stream()
                    .map(k -> k.term() + ":" + PageRankingController.formatWeight(k.weight())).collect(Collectors.joining(", ")));
            model.addAttribute("parsedKeywords", parsed);
            model.addAttribute("trees", trees);
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "sites";
    }
}
