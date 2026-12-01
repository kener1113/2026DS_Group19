package tw.edu.nccu.memedetective.ranking;

/** 抓取網頁的結果狀態。失敗的網頁保留在結果中，但不給分也不排名。 */
public enum FetchStatus {
    OK("成功"),
    INVALID_URL("網址格式不合法"),
    BLOCKED_HOST("拒絕抓取內部或本機網址"),
    HTTP_ERROR("網站回傳錯誤狀態碼"),
    NOT_HTML("內容不是 HTML"),
    TOO_LARGE("網頁超過大小上限"),
    TOO_MANY_REDIRECTS("重新導向次數過多"),
    TIMEOUT("連線逾時"),
    NETWORK_ERROR("網路錯誤"),
    ROBOTS_DISALLOWED("robots.txt 不允許抓取"),
    DUPLICATE("重新導向到已訪問的網頁");

    private final String label;

    FetchStatus(String label) { this.label = label; }

    public String label() { return label; }
}
