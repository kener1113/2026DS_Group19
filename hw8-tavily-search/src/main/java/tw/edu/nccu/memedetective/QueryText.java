package tw.edu.nccu.memedetective;

/**
 * 使用者輸入的查詢字串清理：控制字元（\0、換行等）換成空白並去頭尾空白；
 * 只剩零寬字元（U+200B、BOM 等）的查詢視為空白，不送去搜尋。
 */
public final class QueryText {
    private QueryText() {}

    public static String clean(String q) {
        if (q == null) return "";
        String s = q.replaceAll("\\p{Cc}", " ").strip();
        return s.replaceAll("[\\p{Cf}\\s]", "").isEmpty() ? "" : s;
    }
}
