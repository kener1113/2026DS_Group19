package tw.edu.nccu.memedetective;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import tw.edu.nccu.memedetective.ranking.QueryTerms;
@Controller
public class SearchController {
 private final TavilySearchService service;
 private final DemoCache demo;
 SearchController(TavilySearchService service) { this(service, DemoCache.off()); }
 @org.springframework.beans.factory.annotation.Autowired
 public SearchController(TavilySearchService service, DemoCache demo) { this.service = service; this.demo = demo; }
 @GetMapping("/")
 public String index(@RequestParam(defaultValue="") String q, Model model) {
  return renderSearch(q, !q.isEmpty(), model);
 }
 @GetMapping("/search")
 public String searchPage(@RequestParam(defaultValue="") String q, Model model) {
  return renderSearch(q, true, model);
 }
 private String renderSearch(String q, boolean showSearchPage, Model model) {
  String query = QueryText.clean(q);
  model.addAttribute("q", query);
  model.addAttribute("showSearchPage", showSearchPage);
  if (!q.isEmpty() && query.isEmpty()) model.addAttribute("error", "請輸入搜尋關鍵字。");
  else if (query.length() > 300) model.addAttribute("error", "關鍵字請勿超過 300 個字。");
  else if (!query.isEmpty()) {
   QueryTerms.SymbolQuery sq = QueryTerms.translateSymbols(query);
   String searchQuery = sq.searchQuery();
   if (sq.translated(query)) {
    model.addAttribute("emojiQuery", searchQuery);
    model.addAttribute("symbolHintLabel", sq.hintLabel());
   }
   try {
    var results = service.search(searchQuery);
    model.addAttribute("results", results);
    RelatedTerms.fromSearch(model, query, results);
   }
   catch (TavilySearchService.SearchException e) { model.addAttribute("error", e.getMessage()); }
  }
  return "index";
 }
 @GetMapping("/api/status")
 @ResponseBody
 public Map<String, Object> apiStatus() {
  boolean ready = demo.replay() || service.isApiConfigured();
  String state = demo.replay() ? "REPLAY" : (service.isApiConfigured() ? "ONLINE" : "STANDBY");
  return Map.of("ready", ready, "state", state, "demoMode", demo.mode().name());
 }
}
