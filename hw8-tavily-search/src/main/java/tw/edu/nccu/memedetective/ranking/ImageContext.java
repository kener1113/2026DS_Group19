package tw.edu.nccu.memedetective.ranking;

/**
 * 網頁中某一個 {@code <img>} 周圍的文字證據。空字串代表網頁上沒有這個欄位。
 *
 * @param src     圖片絕對網址（src、data-src 或 srcset 的第一個）
 * @param alt     alt 屬性
 * @param title   title 屬性
 * @param caption 所在 figure 的 figcaption
 * @param nearby  父元素的可見文字（最多 200 字，不含 caption）
 * @param width   width 屬性（沒有則為 0）
 * @param height  height 屬性（沒有則為 0）
 */
public record ImageContext(String src, String alt, String title, String caption, String nearby, int width, int height) {
}
