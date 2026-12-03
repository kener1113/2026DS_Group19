package tw.edu.nccu.memedetective;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/**
 * 最後一道防線：任何沒被各頁處理的例外，都顯示友善的錯誤頁（不露出例外訊息與堆疊），
 * 詳細內容只寫進伺服器 log 供除錯。Demo 時同學亂輸入也不會看到 Whitelabel 錯誤頁。
 */
@ControllerAdvice
public class FriendlyErrorAdvice {
    private static final Logger log = LoggerFactory.getLogger(FriendlyErrorAdvice.class);

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ModelAndView badParameter(MethodArgumentTypeMismatchException e) {
        return page(HttpStatus.BAD_REQUEST, "網址參數格式不正確，請回到首頁重新搜尋。");
    }

    @ExceptionHandler(org.springframework.web.servlet.resource.NoResourceFoundException.class)
    public ModelAndView notFound(Exception e) {
        ModelAndView mv = page(HttpStatus.NOT_FOUND, "網址可能打錯了，請從上方選單回到功能頁。");
        mv.addObject("status", 404);
        return mv;
    }

    @ExceptionHandler(Exception.class)
    public ModelAndView unexpected(Exception e) {
        log.error("未預期的錯誤", e);
        return page(HttpStatus.INTERNAL_SERVER_ERROR, "系統暫時無法處理這個查詢，請換個關鍵字或稍後再試。");
    }

    private static ModelAndView page(HttpStatus status, String message) {
        ModelAndView mv = new ModelAndView("error");
        mv.setStatus(status);
        mv.addObject("friendlyMessage", message);
        mv.addObject("q", "");
        return mv;
    }
}
