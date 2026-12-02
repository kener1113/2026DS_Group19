package tw.edu.nccu.memedetective.image;

import java.util.List;

/**
 * 一個欄位的證據：
 * <ul>
 *   <li>PRESENT：讀到文字，coverage 為 0～1（讀到但沒命中就是 0）。</li>
 *   <li>MISSING：欄位不存在或讀不到（例如沒有來源頁、來源頁抓取失敗、頁面中找不到這張圖），不加分，並記錄原因。</li>
 * </ul>
 * Missing 不代表圖片確定沒有相關文字。
 */
public record Evidence(EvidenceField field, boolean present, String text, double coverage,
                       List<String> matchedTerms, String missingReason) {

    public static Evidence missing(EvidenceField field, String reason) {
        return new Evidence(field, false, "", 0, List.of(), reason);
    }
}
