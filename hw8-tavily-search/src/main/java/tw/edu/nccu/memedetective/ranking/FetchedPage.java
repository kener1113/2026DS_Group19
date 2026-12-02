package tw.edu.nccu.memedetective.ranking;

import java.util.List;

/**
 * 一次網頁抓取的結果。text 是移除 script/style 後的可見文字（含標題），
 * images 是頁面中每個 img 的 alt / title / caption / 附近文字（Stage 3 圖片重排用），
 * links 是頁面中 http/https 超連結的絕對網址（依出現順序、去除 #fragment、不重複）。
 * 失敗時 text 為空字串、links 為空，httpStatus 可能為 0（沒有收到回應）。
 */
public record FetchedPage(String requestedUrl, String finalUrl, FetchStatus status, int httpStatus,
                          String title, String text, String message, List<String> links, List<ImageContext> images) {

    public FetchedPage {
        links = links == null ? List.of() : List.copyOf(links);
        images = images == null ? List.of() : List.copyOf(images);
    }

    public FetchedPage(String requestedUrl, String finalUrl, FetchStatus status, int httpStatus,
                       String title, String text, String message, List<String> links) {
        this(requestedUrl, finalUrl, status, httpStatus, title, text, message, links, List.of());
    }

    public FetchedPage(String requestedUrl, String finalUrl, FetchStatus status, int httpStatus,
                       String title, String text, String message) {
        this(requestedUrl, finalUrl, status, httpStatus, title, text, message, List.of(), List.of());
    }

    public static FetchedPage failure(String url, FetchStatus status, int httpStatus, String message) {
        return new FetchedPage(url, url, status, httpStatus, "", "", message, List.of(), List.of());
    }

    public boolean ok() { return status == FetchStatus.OK; }
}
