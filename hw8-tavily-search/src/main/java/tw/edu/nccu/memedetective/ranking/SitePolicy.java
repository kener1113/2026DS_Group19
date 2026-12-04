package tw.edu.nccu.memedetective.ranking;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 網站與查詢的「梗圖優先」共用規則，供 /pages、/sites、/images 統一使用：
 * <ul>
 *   <li>梗圖專門站清單（KnowYourMeme、Imgflip、Memes.tw 等）</li>
 *   <li>中文字典／成語典／百科非梗圖站清單與標題特徵（避免查「蛤」「血流成河」「漸行漸遠」時字典霸榜）</li>
 *   <li>商業浮水印圖庫清單</li>
 *   <li>梗圖補強查詢產生規則（未含「梗圖／meme」時自動補字）</li>
 * </ul>
 */
public final class SitePolicy {
    public static final double NON_MEME_PENALTY = 0.25;

    public static final Set<String> MEME_HOSTS = Set.of(
            "knowyourmeme.com", "kym-cdn.com", "imgflip.com", "memes.tw", "memeprod.ap-south-1.linodeobjects.com",
            "kapwing.com", "makeameme.org", "memegenerator.net", "tenor.com", "giphy.com", "cheezburger.com",
            "9gag.com", "memedroid.com", "quickmeme.com", "reddit.com", "redd.it");

    public static final Set<String> STOCK_PHOTO_HOSTS = Set.of(
            "shutterstock.com", "gettyimages.com", "istockphoto.com", "alamy.com",
            "dreamstime.com", "123rf.com", "depositphotos.com", "vecteezy.com");

    public static final Set<String> DICTIONARY_HOSTS = Set.of(
            "moe.edu.tw", "cloud.edu.tw", "dict.edu.tw", "moedict.tw", "zdic.net", "wiktionary.org",
            "hanyu.baidu.com", "baike.baidu.com", "chazidian.com", "cidianwang.com", "cdict.net",
            "dict.cn", "iciba.com", "youdao.com", "hanzi5.com", "strokeorder.info");

    public static final Pattern ALREADY_MEME_QUERY = Pattern.compile("(?i)\\bmemes?\\b|梗圖|迷因|表情包|ミーム|밈");
    public static final Pattern HAS_HAN = Pattern.compile("\\p{IsHan}");
    public static final Pattern MEME_FEATURE_TEXT = Pattern.compile(
            "(?i)\\b(memes?|template|caption|comic|panel|reaction|macro|shitpost)\\b|梗圖|迷因|表情包|原圖|對話框|暴漫");
    public static final Pattern DICTIONARY_TEXT = Pattern.compile(
            "國語辭典|成語典|成語辭典|萌典|漢典|教育百科|維基詞典|康熙字典|筆順|部首|釋義|近義詞|反義詞|造句|字典|辭典");

    private SitePolicy() {}

    public static String matchingHost(Set<String> domains, String... urls) {
        for (String url : urls) {
            if (url == null || url.isBlank()) continue;
            String host = SiteExplorer.hostOf(url);
            if (host == null) continue;
            for (String d : domains) {
                if (host.equals(d) || host.endsWith("." + d)) return d;
            }
        }
        return null;
    }

    /** 判斷網頁或網站是否屬於字典／成語典／百科頁（若明確含梗圖字眼則不誤殺）。 */
    public static String dictionaryReason(String url, String title) {
        String dictHost = matchingHost(DICTIONARY_HOSTS, url);
        if (dictHost != null) return "字典／百科網站（" + dictHost + "），非梗圖";
        if (title != null && !title.isBlank()) {
            Matcher dm = DICTIONARY_TEXT.matcher(title);
            if (dm.find() && !MEME_FEATURE_TEXT.matcher(title).find()) {
                return "標題含「" + dm.group() + "」，疑似字典／釋義頁而非梗圖";
            }
        }
        return "";
    }

    /** 若使用者查詢未含「梗圖／meme」等字眼，產生一組梗圖補強查詢；已含則回傳空字串。 */
    public static String memeQueryFor(String query) {
        if (query == null || query.isBlank() || ALREADY_MEME_QUERY.matcher(query).find()) return "";
        return HAS_HAN.matcher(query).find() ? query + " 梗圖" : query + " meme";
    }
}
