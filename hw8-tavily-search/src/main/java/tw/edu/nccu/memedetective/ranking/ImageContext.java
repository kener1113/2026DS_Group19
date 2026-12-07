package tw.edu.nccu.memedetective.ranking;

import java.util.List;

/**
 * 網頁中某一個 {@code <img>} 周圍的文字證據。空字串代表網頁上沒有這個欄位。
 *
 * @param src       圖片主要絕對網址（src、data-src 或 srcset 的第一個）
 * @param alt       alt 屬性
 * @param title     title 屬性
 * @param caption   所在 figure 的 figcaption
 * @param nearby    父元素的可見文字（最多 200 字，不含 caption）
 * @param width     width 屬性（沒有則為 0）
 * @param height    height 屬性（沒有則為 0）
 * @param extraSrcs 同一個 {@code <img>} 上額外的候選網址（如 srcset、data-src、data-original）
 */
public record ImageContext(String src, String alt, String title, String caption, String nearby,
                           int width, int height, List<String> extraSrcs) {
    public ImageContext {
        extraSrcs = extraSrcs == null ? List.of() : List.copyOf(extraSrcs);
    }

    public ImageContext(String src, String alt, String title, String caption, String nearby, int width, int height) {
        this(src, alt, title, caption, nearby, width, height, List.of());
    }
}
