package tw.edu.nccu.memedetective.ranking;

/**
 * 一次網頁抓取的結果。text 是移除 script/style 後的可見文字（含標題）。
 * 失敗時 text 為空字串，httpStatus 可能為 0（沒有收到回應）。
 */
public record FetchedPage(String requestedUrl, String finalUrl, FetchStatus status, int httpStatus,
                          String title, String text, String message) {

    public static FetchedPage failure(String url, FetchStatus status, int httpStatus, String message) {
        return new FetchedPage(url, url, status, httpStatus, "", "", message);
    }

    public boolean ok() { return status == FetchStatus.OK; }
}
