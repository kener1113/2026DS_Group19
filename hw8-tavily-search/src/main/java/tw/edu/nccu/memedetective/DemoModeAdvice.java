package tw.edu.nccu.memedetective;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** 每一頁都知道目前是否在 Demo 錄製／重播模式，頁面上會標示，避免把存檔誤當即時結果。 */
@ControllerAdvice
public class DemoModeAdvice {
    private final DemoCache demo;

    public DemoModeAdvice(DemoCache demo) {
        this.demo = demo;
    }

    @ModelAttribute("demoMode")
    public String demoMode() {
        return demo.mode().name();
    }
}
