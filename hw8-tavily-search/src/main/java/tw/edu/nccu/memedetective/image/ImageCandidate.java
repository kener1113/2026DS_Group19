package tw.edu.nccu.memedetective.image;

import java.net.URI;
import java.util.Locale;

/**
 * 一張候選圖片與它的來源頁（Proposal 的 ImageCandidate）。
 *
 * @param imageUrl      圖片網址
 * @param sourcePageUrl 圖片所在的網頁；Tavily 頂層圖片沒有提供來源時為空字串（Missing，不代表沒有來源）
 * @param sourceTitle   來源頁標題（Tavily 回傳）
 * @param apiDescription Tavily 產生的圖片描述；不是網頁上的 Alt 或 Caption，不能當作圖片原文證據
 * @param apiRank       在這次查詢中依 API 回傳順序攤平後的順位（1 起算）
 * @param resultRank    來源頁在搜尋結果中的順位（1 起算）；沒有來源頁時為 0
 * @param queryId       產生這個候選的查詢字串
 * @param origin        候選來自 Tavily 頂層圖片或結果網頁
 * @param sourceEvidence 頂層圖片的來源頁是怎麼對應到的（空字串 = 結果網頁本身或沒有來源）
 */
public record ImageCandidate(String imageUrl, String sourcePageUrl, String sourceTitle, String apiDescription,
                             int apiRank, int resultRank, String queryId, Origin origin, String sourceEvidence) {

    public ImageCandidate(String imageUrl, String sourcePageUrl, String sourceTitle, String apiDescription,
                          int apiRank, int resultRank, String queryId, Origin origin) {
        this(imageUrl, sourcePageUrl, sourceTitle, apiDescription, apiRank, resultRank, queryId, origin, "");
    }

    /** 候選從哪裡來：Tavily 頂層圖片搜尋、某一筆搜尋結果網頁裡擷取的圖片，或本機梗圖庫（描述放在 apiDescription）。 */
    public enum Origin { TOP_LEVEL, RESULT_PAGE, LOCAL_LIBRARY }

    public boolean hasSource() {
        return sourcePageUrl != null && !sourcePageUrl.isEmpty();
    }

    /** 若此候選來自 Instagram／Threads／Facebook，回傳官方公開內嵌預覽資訊（不影響排序分數）。 */
    public SocialEmbed socialEmbed() {
        return SocialEmbed.resolve(imageUrl, sourcePageUrl);
    }

    public boolean hasSocialEmbed() {
        return socialEmbed() != null;
    }

    public String embedUrl() {
        SocialEmbed e = socialEmbed();
        return e == null ? "" : e.embedUrl();
    }

    public String embedPostUrl() {
        SocialEmbed e = socialEmbed();
        return e == null ? "" : e.postUrl();
    }

    public String embedPlatform() {
        SocialEmbed e = socialEmbed();
        return e == null ? "" : e.platform();
    }

    /** 候選配對鍵：正規化後的 (imageUrl, sourcePageUrl)。同一張圖出現在不同來源頁會保留成不同候選。 */
    public static String pairKey(String imageUrl, String sourcePageUrl) {
        return normalize(imageUrl) + "\n" + (sourcePageUrl == null || sourcePageUrl.isEmpty() ? "" : normalize(sourcePageUrl));
    }

    public String pairKey() {
        return pairKey(imageUrl, sourcePageUrl);
    }

    static String normalize(String url) {
        try {
            URI u = URI.create(url.strip());
            String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT);
            String host = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            String path = u.getRawPath() == null || u.getRawPath().isEmpty() ? "/" : u.getRawPath();
            String query = u.getRawQuery() == null ? "" : "?" + u.getRawQuery();
            String port = u.getPort() == -1 ? "" : ":" + u.getPort();
            return scheme + "://" + host + port + path + query;
        } catch (IllegalArgumentException e) {
            return url.strip();
        }
    }
}
