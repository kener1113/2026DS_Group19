package tw.edu.nccu.memedetective.ranking;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 網站與查詢的「梗圖優先」共用規則，供 /pages、/sites、/images 統一使用：
 * <ul>
 *   <li>多語系梗圖專門站清單（KnowYourMeme、Imgflip、Memes.tw、Bokete、FMKorea、Pikabu 等）</li>
 *   <li>多語系字典／翻譯／維基百科、電商／去背素材／AI 提示詞農場、小說書城、新聞媒體、影片縮圖的分級降權規則</li>
 *   <li>商業浮水印圖庫清單</li>
 *   <li>不可由 Jsoup BFS 抓取的登入牆／反爬蟲社群站清單（/sites 選站略過用）</li>
 *   <li>依語系自動補齊在地梗圖補強詞（中→梗圖、日→ミーム、韓→밈、俄→мем、英歐→meme）</li>
 * </ul>
 */
public final class SitePolicy {
    public static final double NON_MEME_PENALTY = 0.25;
    public static final double SHOP_CLIPART_PENALTY = 0.35;
    public static final double NOVEL_PENALTY = 0.35;
    public static final double NEWS_PENALTY = 0.45;
    public static final double VIDEO_PENALTY = 0.65;
    public static final double PAGE_MEME_BOOST = 1.6;

    public record Penalty(double factor, String reason) {
        public static final Penalty NONE = new Penalty(1.0, "");
        public boolean applied() { return factor < 1.0 && !reason.isEmpty(); }
    }

    public static final Set<String> MEME_HOSTS = Set.of(
            "knowyourmeme.com", "kym-cdn.com", "imgflip.com", "memes.tw", "memeprod.ap-south-1.linodeobjects.com",
            "kapwing.com", "makeameme.org", "memegenerator.net", "tenor.com", "giphy.com", "cheezburger.com",
            "9gag.com", "memedroid.com", "quickmeme.com", "ifunny.co", "memecenter.com", "reddit.com", "redd.it",
            "store.line.me", "stickershop.line-scdn.net", "truth.bahamut.com.tw",
            "doutula.com", "fabiaoqing.com", "biaoqing.com", "pinimg.com", "pinterest.com",
            // 日／韓／俄在地梗圖與迷因社群站
            "bokete.jp", "dic.nicovideo.jp", "dic.pixiv.net",
            "fmkorea.com",
            "pikabu.ru", "meme-arsenal.com", "mem-hub.ru", "joyreactor.cc");

    /** 自動產生頭像的服務：圖是依亂數種子或帳號畫出來的，不可能是使用者要找的梗圖（實測「蛤貓」排第 2 的機器人頭像）。 */
    public static final Set<String> AVATAR_GENERATOR_HOSTS = Set.of(
            "dicebear.com", "gravatar.com", "robohash.org", "ui-avatars.com", "multiavatar.com");

    public static final Set<String> STOCK_PHOTO_HOSTS = Set.of(
            "shutterstock.com", "gettyimages.com", "istockphoto.com", "alamy.com",
            "dreamstime.com", "123rf.com", "depositphotos.com", "vecteezy.com");

    /** 電商周邊商品、去背 PNG 素材站與 AI 提示詞農場（實測常以高 SEO 壓過真實梗圖）。 */
    public static final Set<String> SHOP_CLIPART_HOSTS = Set.of(
            "amazon.com", "amazon.co.jp", "ebay.com", "aliexpress.com", "walmart.com", "shopee.tw", "rakuten.co.jp",
            "redbubble.com", "teepublic.com", "etsy.com",
            "klipartz.com", "pngegg.com", "pngwing.com", "cleanpng.com", "pngtree.com",
            "pngitem.com", "kindpng.com", "favpng.com", "stickpng.com", "freepik.com",
            "seaart.ai", "civitai.com", "prompthero.com");

    public static final Set<String> DICTIONARY_HOSTS = Set.of(
            "moe.edu.tw", "cloud.edu.tw", "dict.edu.tw", "moedict.tw", "zdic.net", "wiktionary.org",
            "hanyu.baidu.com", "baike.baidu.com", "chazidian.com", "cidianwang.com", "cdict.net",
            "dict.cn", "iciba.com", "youdao.com", "hanzi5.com", "strokeorder.info",
            "wikipedia.org", "baike.sogou.com", "baike.so.com", "baike.com", "hudong.com",
            "glosbe.com", "linguee.com", "linguee.cn", "reverso.net", "deepl.com", "translate.google.com",
            "cambridge.org", "merriam-webster.com", "oxfordlearnersdictionaries.com", "collinsdictionary.com",
            "dictionary.com", "thefreedictionary.com", "britannica.com",
            "weblio.jp", "jisho.org", "kotobank.jp",
            "dic.naver.com", "dic.daum.net",
            "larousse.fr", "dle.rae.es", "duden.de", "gramota.ru",
            "bab.la", "tatoeba.org", "wordreference.com",
            "tw.dictionary.search.yahoo.com", "hk.dictionary.search.yahoo.com",
            "kknews.cc", "read01.com",
            "newton.com.tw", "jendow.com.tw", "themoviedb.org", "imdb.com",
            "mzi8.com", "yw11.com", "qmw.cn");

    public static final Set<String> NOVEL_HOSTS = Set.of(
            "qidian.com", "jjwxc.net", "fanqienovel.com", "penana.com", "kadokado.com.tw",
            "69shuba.com", "69shu.com", "biquge.com", "biquge.co", "uukanshu.com", "uukanshu.net",
            "czbooks.net", "sto.cx", "esjzone.cc", "wenku8.net", "readmoo.com", "books.com.tw",
            "kobo.com", "wattpad.com", "webnovel.com", "popo.tw", "mirrorfiction.com",
            "linovelib.com", "sfacg.com", "ciweimao.com",
            "archiveofourown.org", "fanfiction.net", "syosetu.com", "kakuyomu.jp", "novelpia.com");

    public static final Set<String> VIDEO_HOSTS = Set.of(
            "youtube.com", "youtu.be", "ytimg.com", "bilibili.com", "hdslb.com",
            "tiktok.com", "tiktokcdn.com", "douyin.com", "twitch.tv", "nicovideo.jp",
            "vimeo.com", "dailymotion.com");

    public static final Set<String> NEWS_HOSTS = Set.of(
            "udn.com", "ltn.com.tw", "chinatimes.com", "ettoday.net", "setn.com", "tvbs.com.tw",
            "storm.mg", "cna.com.tw", "nownews.com", "mirrormedia.mg", "ebc.net.tw", "cts.com.tw",
            "ttv.com.tw", "ftvnews.com.tw", "pts.org.tw", "bbc.com", "nytimes.com", "reuters.com",
            "cnn.com", "thenewslens.com", "cw.com.tw", "businessweekly.com.tw");

    /** 需登入／反爬蟲／純 JS 空殼，Jsoup BFS 探索極易失敗的社群站（供 /sites 選站避開）。 */
    public static final Set<String> UNCRAWLABLE_SOCIAL_HOSTS = Set.of(
            "instagram.com", "threads.net", "threads.com", "facebook.com", "fb.com",
            "reddit.com", "x.com", "twitter.com", "tiktok.com", "xiaohongshu.com", "dcard.tw");

    public static final Pattern ALREADY_MEME_QUERY = Pattern.compile(
            "(?i)\\b(memes?|m[eè]mes?|momos?|plantillas?)\\b"
                    + "|(?<![\\p{L}\\p{N}])мемы?(?![\\p{L}\\p{N}])"
                    + "|梗圖|迷因|表情包|ミーム|ネタ画像|コラ画像|クソコラ|밈|짤방"
                    + "|(?<![\\p{IsHangul}])짤(?![\\p{IsHangul}]{2,})");
    public static final Pattern HAS_KANA = Pattern.compile("[\\p{IsHiragana}\\p{IsKatakana}]");
    public static final Pattern HAS_HANGUL = Pattern.compile("\\p{IsHangul}");
    public static final Pattern HAS_CYRILLIC = Pattern.compile("\\p{IsCyrillic}");
    public static final Pattern HAS_HAN = Pattern.compile("\\p{IsHan}");
    public static final Pattern MEME_FEATURE_TEXT = Pattern.compile(
            "(?i)\\b(memes?|m[eè]mes?|template|caption|comic|panel|reaction|macro|shitpost|gif|momos?|plantillas?)\\b"
                    + "|(?<![\\p{L}\\p{N}])мемы?(?![\\p{L}\\p{N}])"
                    + "|梗圖|迷因|表情包|貼圖|原圖|對話框|暴漫|二創"
                    + "|ミーム|ネタ画像|コラ画像|クソコラ"
                    + "|밈|짤방|(?<![\\p{IsHangul}])짤(?![\\p{IsHangul}]{2,})");
    public static final Pattern DICTIONARY_TEXT = Pattern.compile(
            "(?i)國語辭典|成語典|成語辭典|萌典|漢典|教育百科|百科全書|百科知識|維基詞典|維基百科|wikipedia|名字的(?:含[义義]|寓意)|姓名學|姓名测试|康熙字典|筆順|部首|釋義|近義詞|反義詞|造句|字典|辭典|詞典|雙語例句|英文翻譯|英譯|中譯|英文怎麼說|翻譯|文化百科|傳統文化"
                    + "|\\b(dictionary|definitions?|meaning of|synonyms|dictionnaire|d[eé]finitions?|diccionario|definici[oó]n|w[oö]rterbuch|bedeutung)\\b"
                    + "|(?<![\\p{L}\\p{N}])словарь(?![\\p{L}\\p{N}])"
                    + "|辞書|辞典|国語辞典|意味や使い方|국어사전|사전|뜻");
    public static final Pattern NOVEL_TEXT = Pattern.compile(
            "(?i)小說|最新章節|章節列表|連載|全本|全文閱讀|電子書|書評|讀墨|博客來|輕小說|同人文|第[一二三四五六七八九十百千萬0-9]+章"
                    + "|\\b(chapter\\s+\\d+|fanfiction|novel)\\b|小説|웹소설");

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

    /** 判斷網址是否屬於已知登入牆／反爬蟲社群站（/sites BFS 探索易失敗）。 */
    public static String uncrawlableSocialHost(String url) {
        return matchingHost(UNCRAWLABLE_SOCIAL_HOSTS, url);
    }

    /** 判斷網頁或網站是否屬於梗圖專門站或標題明確含梗圖特徵。 */
    public static String memePageReason(String url, String title) {
        String memeHost = matchingHost(MEME_HOSTS, url);
        if (memeHost != null) return "梗圖專門站（" + memeHost + "）";
        if (title != null && !title.isBlank()) {
            Matcher m = MEME_FEATURE_TEXT.matcher(title);
            if (m.find()) return "標題含梗圖特徵「" + m.group() + "」";
        }
        return "";
    }

    /** 判斷網頁或網站是否屬於字典／翻譯／維基百科頁（若明確含梗圖字眼則不誤殺）。 */
    public static String dictionaryReason(String url, String title) {
        String dictHost = matchingHost(DICTIONARY_HOSTS, url);
        if (dictHost != null) return "翻譯／字典／百科網站（" + dictHost + "），非梗圖";
        if (title != null && !title.isBlank()) {
            Matcher dm = DICTIONARY_TEXT.matcher(title);
            if (dm.find() && !MEME_FEATURE_TEXT.matcher(title).find()) {
                return "標題含「" + dm.group() + "」，疑似字典／翻譯／百科頁而非梗圖";
            }
        }
        return "";
    }

    /** 分級非梗圖降權：字典／翻譯／維基(0.25) > 電商／去背／AI 農場(0.35) > 小說書城(0.35) > 新聞媒體(0.45)；若標題明確含梗圖特徵則豁免小說與新聞。 */
    public static Penalty nonMemePagePenalty(String url, String title) {
        String dict = dictionaryReason(url, title);
        if (!dict.isEmpty()) return new Penalty(NON_MEME_PENALTY, dict);
        String shopHost = matchingHost(SHOP_CLIPART_HOSTS, url);
        if (shopHost != null) return new Penalty(SHOP_CLIPART_PENALTY, "電商／素材／AI 提示詞網站（" + shopHost + "），非原始梗圖");
        boolean hasMemeTitle = title != null && !title.isBlank() && MEME_FEATURE_TEXT.matcher(title).find();
        if (!hasMemeTitle) {
            String novelHost = matchingHost(NOVEL_HOSTS, url);
            if (novelHost != null) return new Penalty(NOVEL_PENALTY, "小說／書城網站（" + novelHost + "），非梗圖");
            if (title != null && !title.isBlank()) {
                Matcher nm = NOVEL_TEXT.matcher(title);
                if (nm.find()) return new Penalty(NOVEL_PENALTY, "標題含「" + nm.group() + "」，疑似小說／書城而非梗圖");
            }
            String newsHost = matchingHost(NEWS_HOSTS, url);
            if (newsHost != null) return new Penalty(NEWS_PENALTY, "新聞媒體網站（" + newsHost + "），非梗圖");
        }
        return Penalty.NONE;
    }

    /**
     * 若使用者查詢未含各語系梗圖字眼，依查詢文字腳本產生對應的在地梗圖補強查詢；已含則回傳空字串。
     * 優先序：日文假名（避免含漢字日文被誤補繁中「梗圖」）→ 韓文 → 西里爾（俄）→ 漢字（中）→ 拉丁／其他（英歐）。
     */
    public static String memeQueryFor(String query) {
        if (query == null || query.isBlank()) return "";
        String base = QueryTerms.toSearchQuery(query);
        if (base.isBlank() || ALREADY_MEME_QUERY.matcher(base).find()) return "";
        if (HAS_KANA.matcher(base).find()) return base + " ミーム";
        if (HAS_HANGUL.matcher(base).find()) return base + " 밈";
        if (HAS_CYRILLIC.matcher(base).find()) return base + " мем";
        if (HAS_HAN.matcher(base).find()) return base + " 梗圖";
        return base + " meme";
    }
}
