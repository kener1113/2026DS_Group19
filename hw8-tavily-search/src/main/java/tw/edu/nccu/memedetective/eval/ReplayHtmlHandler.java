package tw.edu.nccu.memedetective.eval;

import java.util.Map;
import tw.edu.nccu.memedetective.ranking.FetchStatus;
import tw.edu.nccu.memedetective.ranking.FetchedPage;
import tw.edu.nccu.memedetective.ranking.HtmlHandler;

/** 從存檔重播來源頁；沒有存檔的網址回傳抓取失敗，不連網路。 */
public class ReplayHtmlHandler extends HtmlHandler {
    private final Map<String, FetchedPage> pages;

    public ReplayHtmlHandler(Map<String, FetchedPage> pages) {
        this.pages = Map.copyOf(pages);
    }

    @Override
    public FetchedPage fetch(String url) {
        FetchedPage p = pages.get(url);
        return p != null ? p : FetchedPage.failure(url, FetchStatus.NETWORK_ERROR, 0, "存檔中沒有這個網頁");
    }
}
