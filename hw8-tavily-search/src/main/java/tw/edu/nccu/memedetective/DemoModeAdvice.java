package tw.edu.nccu.memedetective;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * 每一頁都知道目前是否在 Demo 錄製／重播模式，以及後端 API 金鑰是否已就緒（只輸出布林與狀態碼，絕不外洩金鑰原文）。
 */
@ControllerAdvice
public class DemoModeAdvice {
    private final DemoCache demo;
    private final TavilySearchService tavily;

    public DemoModeAdvice(DemoCache demo, TavilySearchService tavily) {
        this.demo = demo;
        this.tavily = tavily;
    }

    @ModelAttribute("demoMode")
    public String demoMode() {
        return demo.mode().name();
    }

    @ModelAttribute("apiReady")
    public boolean apiReady() {
        return demo.replay() || tavily.isApiConfigured();
    }

    @ModelAttribute("apiState")
    public String apiState() {
        if (demo.replay()) return "REPLAY";
        return tavily.isApiConfigured() ? "ONLINE" : "STANDBY";
    }
}
