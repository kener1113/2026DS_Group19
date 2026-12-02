package tw.edu.nccu.memedetective;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** 圖片候選頁：顯示 Tavily 即時回傳、且能對應到來源頁的圖片（依 API 原始順位，尚未重排）。 */
@Controller
public class ImageSearchController {
    static final int MAX_RESULTS = 10;
    private final TavilySearchService service;

    public ImageSearchController(TavilySearchService service) {
        this.service = service;
    }

    @GetMapping("/images")
    public String images(@RequestParam(defaultValue = "") String q, Model model) {
        String query = q.strip();
        model.addAttribute("q", query);
        if (query.isEmpty()) return "images";
        if (query.length() > 300) {
            model.addAttribute("error", "關鍵字請勿超過 300 個字。");
            return "images";
        }
        try {
            model.addAttribute("result", service.searchImages(query, MAX_RESULTS));
        } catch (TavilySearchService.SearchException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "images";
    }
}
