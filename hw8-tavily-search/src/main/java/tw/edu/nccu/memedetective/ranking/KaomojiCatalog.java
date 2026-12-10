package tw.edu.nccu.memedetective.ranking;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 顏文字（Kaomoji）與常見西式／網路表情符號語意檢索與轉譯目錄（零外部相依）。
 *
 * <p>解決搜尋引擎對純顏文字（如 {@code (╯°□°）╯︵ ┻━┻}、{@code ¯\_(ツ)_/¯}、{@code (´・ω・`)}、{@code (T_T)}、{@code ฅ^•ﻌ•^ฅ}）
 * 容易回傳不相關結果或編碼錯誤，以及梗圖網頁多以中／英文情緒詞記載的問題：
 * <ul>
 *   <li><b>第一層（高頻顏文字精準字典）</b>：內建逾百組常見日式顏文字與動作表情，於 NFKC 正規化後採最長優先比對，
 *       完整保留內含空白、括號與 {@code ✿}/{@code ♥} 等裝飾符號的顏文字（不與 Emoji 拆分衝突）。</li>
 *   <li><b>第二層（邊界防護西式／網路表情詞）</b>：支援 {@code QAQ}、{@code QQ}、{@code orz}、{@code XD}、{@code uwu}、{@code OwO}、
 *       {@code :D}、{@code :(}、{@code :3}、{@code T_T}、{@code O_O}、{@code -_-}、{@code ^_^}、{@code <3} 等，
 *       嚴格檢查字詞與網址邊界，避免誤判 {@code http://}、{@code 10:30}、{@code Re:Zero}、{@code a:b:c}、{@code java == equals}。</li>
 *   <li><b>第三層（未收錄顏文字結構推導）</b>：對未收錄之括號顏文字變體（如 {@code (╯‵▽′)╯︵ ┻━┻}、{@code (；´Д`)}、{@code (*ΦωΦ*)}）
 *       以結構特徵分類情緒（翻桌、生氣、哭、震驚、可愛、貓、熊、抱抱、開心、無言等），同時排除一般中英文括號文字與數學式。</li>
 * </ul>
 */
public final class KaomojiCatalog {
    public record KaomojiEntry(String en, String zh, List<String> aliases) {}

    public record Segment(String text, boolean kaomoji, KaomojiEntry entry) {}

    private static final Pattern MULTI_SPACE = Pattern.compile("\\s+");
    private static final Pattern ASCII_THREE_LETTERS = Pattern.compile("[a-zA-Z]{3,}");
    private static final Pattern HAS_ASCII_WORD = Pattern.compile("[a-zA-Z]{2,}");
    private static final Pattern NON_KAOMOJI_HAN = Pattern.compile("[\\p{IsHan}&&[^益皿一]]");

    /** 強顏文字特徵字元（配合 canonicalKey 小寫化後比對，可靠辨識未收錄顏文字）。 */
    private static final String STRONG_CUES =
            "ωд皿益ಥ╥πಠ눈¬╬╯┻┬ツᴥﻌع∀▽△≧≦◕✿✧♥♡σφ⊙°・•ﾟ゚´\u0301\u0304¯﹏‿︶︿ヮ〇ェεзっづつงฅლ╹◡▔òó‵′〃⁄";

    /** 未收錄括號顏文字候選樣式（含可選左右手臂與拋出物）。 */
    private static final Pattern STRUCTURAL_KAOMOJI = Pattern.compile(
            "(?:[ヽヾノﾉ╯つづっงฅლσw\\\\/\\u0304¯]{0,2})"
                    + "\\([^()\\r\\n]{2,26}\\)"
                    + "(?:[ノﾉ╯つづっงฅლ☆✧♡♪o\\\\/\\u0304¯]{0,4}(?:\\s*[︵(彡]*\\s*(?:┻[━─-]*┻|┬[─━-]*┬))?)");

    /** 必須嚴格具備非字母／非網址邊界的短表情或西式顏文字。 */
    private static final Map<String, KaomojiEntry> BOUNDED_CATALOG = new LinkedHashMap<>();
    /** 含括號或特殊 Unicode 符號的多字元顏文字（允許無空白直接鄰接中文字，例如「白貓(T_T)」）。 */
    private static final Map<String, KaomojiEntry> SYMBOLIC_CATALOG = new LinkedHashMap<>();
    /** 供查詢匹配用的排序鍵（最長優先）。 */
    private static final List<String> SORTED_SYMBOLIC_KEYS;
    private static final List<String> SORTED_BOUNDED_KEYS;

    static {
        // 1. 翻桌與放回桌子
        addSymbolic("(╯°□°）╯︵ ┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(╯°□°)╯︵ ┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(╯°□°）╯︵┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(╯°□°)╯︵┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(╯°Д°)╯︵ ┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(╯‵□′)╯︵ ┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(╯‵□′)╯︵┻━┻", "table flip angry", "翻桌", "flip table", "rage", "生氣", "掀桌");
        addSymbolic("(ノಠ益ಠ)ノ彡┻━┻", "table flip angry", "翻桌", "flip table", "rage", "暴怒", "生氣");
        addSymbolic("(ノ｀Д´)ノ彡┻━┻", "table flip angry", "翻桌", "flip table", "rage", "暴怒", "生氣");
        addSymbolic("┻━┻", "table flip angry", "翻桌", "flip table", "rage");
        addSymbolic("┬─┬ノ( º _ ºノ)", "put table back calm", "放回桌子", "table", "calm", "冷靜");
        addSymbolic("┬─┬ノ(º_ºノ)", "put table back calm", "放回桌子", "table", "calm", "冷靜");
        addSymbolic("┬─┬", "put table back calm", "放回桌子", "calm");

        // 2. 攤手 / 無奈
        addSymbolic("¯\\_(ツ)_/¯", "shrug idk", "攤手", "shrugging", "whatever", "無奈");
        addSymbolic("¯\\_(ツ)_/¯", "shrug idk", "攤手", "shrugging", "whatever", "無奈");
        addSymbolic("\\_(ツ)_/", "shrug idk", "攤手", "shrugging", "whatever", "無奈");

        // 3. 壞笑 / 奸笑 / 得意
        addSymbolic("( ͡° ͜ʖ ͡°)", "lenny face smirk", "壞笑", "lenny", "smug", "奸笑", "得意");
        addSymbolic("(☞ﾟヮﾟ)☞", "finger guns cool", "得意", "cool", "pointing", "讚");
        addSymbolic("☜(ﾟヮﾟ☜)", "finger guns cool", "得意", "cool", "pointing");
        addSymbolic("(¬‿¬)", "smirk smug", "奸笑", "smirking", "得意");
        addSymbolic("(￣ー￣)", "smug smirk", "得意", "smirk", "奸笑");
        addSymbolic("(￣▽￣)", "happy smirk", "開心", "smiling", "得意");

        // 4. 無言 / 鄙視 / 傻眼 / 死魚眼
        addSymbolic("(ಠ_ಠ)", "disapproval stare", "無言", "look of disapproval", "judging", "傻眼", "鄙視");
        addSymbolic("ಠ_ಠ", "disapproval stare", "無言", "look of disapproval", "judging", "傻眼", "鄙視");
        addSymbolic("(눈_눈)", "disapproval stare", "無言", "glare", "deadpan", "傻眼", "鄙視");
        addSymbolic("눈_눈", "disapproval stare", "無言", "glare", "deadpan", "傻眼", "鄙視");
        addSymbolic("(¬_¬)", "side eye unamused", "白眼", "unamused", "annoyed", "無言", "傻眼");
        addSymbolic("¬_¬", "side eye unamused", "白眼", "unamused", "annoyed", "無言", "傻眼");
        addSymbolic("(-_-;)", "awkward sweat", "尷尬", "sweating", "unamused", "無言");
        addSymbolic("(・_・;)", "awkward sweat", "尷尬", "nervous", "sweating", "無言");
        addSymbolic("(；一_一)", "unamused awkward", "無言", "awkward", "sweating", "傻眼");
        addSymbolic("（；￣ェ￣）", "awkward speechless", "無言", "awkward", "embarrassed", "傻眼");
        addSymbolic("(-_-)", "deadpan unamused", "無言", "poker face", "tired", "傻眼");
        addSymbolic("(._.)", "awkward shy", "無奈", "sad", "awkward");
        addSymbolic("(´-ω-`)", "tired unamused", "無奈", "thinking", "sigh");
        addSymbolic("= =+", "speechless angry", "無言", "annoyed", "傻眼");
        addSymbolic("= =#", "speechless angry", "無言", "angry", "傻眼");
        addSymbolic("=_=", "speechless deadpan", "無言", "unamused", "tired", "傻眼");
        addBounded("= =", "speechless deadpan", "無言", "unamused", "傻眼");
        addBounded("-_-", "deadpan unamused", "無言", "poker face", "傻眼");
        addBounded(">_>", "side eye suspicious", "偷看", "side eye", "awkward", "懷疑");
        addBounded("<_<", "side eye suspicious", "偷看", "side eye", "awkward", "懷疑");

        // 5. 哭 / 難過 / 委屈 / 崩潰 / 跪了
        addSymbolic("(T_T)", "crying sad", "哭", "cry", "tears", "難過", "大哭");
        addSymbolic("(T^T)", "crying sad", "哭", "cry", "tears", "難過", "大哭");
        addSymbolic("(ToT)", "crying sad", "哭", "cry", "tears", "難過", "大哭");
        addSymbolic("(;_;)", "crying sad", "哭", "cry", "tears", "難過");
        addSymbolic("(;-;)", "crying sad", "哭", "cry", "tears", "難過");
        addSymbolic("(ಥ_ಥ)", "crying sad", "哭", "sobbing", "tears", "大哭", "難過");
        addSymbolic("ಥ_ಥ", "crying sad", "哭", "sobbing", "tears", "大哭", "難過");
        addSymbolic("(ಥ﹏ಥ)", "crying sad", "哭", "sobbing", "tears", "大哭", "委屈");
        addSymbolic("ಥ﹏ಥ", "crying sad", "哭", "sobbing", "tears", "大哭", "委屈");
        addSymbolic("(╥_╥)", "crying sad", "哭", "sobbing", "tears", "大哭");
        addSymbolic("╥_╥", "crying sad", "哭", "sobbing", "tears", "大哭");
        addSymbolic("(π_π)", "crying sad", "哭", "tears", "難過");
        addSymbolic("(つд⊂)", "crying hiding", "哭", "sad", "scared", "崩潰");
        addSymbolic("(つД`)ノ", "crying sad", "哭", "sobbing", "大哭");
        addSymbolic("(´;ω;`)", "crying sad", "哭", "tears", "委屈", "難過");
        addSymbolic("(´；ω；`)", "crying sad", "哭", "tears", "委屈", "難過");
        addSymbolic("(;´д｀)", "crying exhausted", "崩潰", "stressed", "sad", "哭");
        addSymbolic("(｡•́︿•̀｡)", "sad pleading", "委屈", "sad", "pouting", "難過");
        addSymbolic("(っ˘̩╭╮˘̩)っ", "sad hug crying", "委屈", "crying", "hug", "求安慰");
        addSymbolic("(QAQ)", "crying sad", "哭", "cry", "sad", "大哭", "委屈");
        addSymbolic("(Q_Q)", "crying sad", "哭", "cry", "sad", "難過");
        addSymbolic("○|￣|_", "orz defeated", "跪了", "kneeling", "collapse", "崩潰");
        addBounded("T_T", "crying sad", "哭", "cry", "tears", "難過");
        addBounded("T^T", "crying sad", "哭", "cry", "tears", "難過");
        addBounded(";_;", "crying sad", "哭", "cry", "tears", "難過");
        addBounded(";-;", "crying sad", "哭", "cry", "tears", "難過");
        addBounded("Q_Q", "crying sad", "哭", "cry", "sad", "難過");
        addBounded("QAQ", "crying sad", "哭", "cry", "sad", "大哭", "委屈");
        addBounded("QQ", "crying sad", "哭", "sad", "難過", "委屈");
        addBounded("orz", "orz defeated", "跪了", "kneeling", "collapse", "崩潰", "佩服");
        addBounded("OTZ", "orz defeated", "跪了", "kneeling", "collapse", "崩潰");
        addBounded("OTL", "orz defeated", "跪了", "kneeling", "collapse", "崩潰");

        // 6. 生氣 / 暴怒 / 戰鬥 / 肌肉
        addSymbolic("(╬ Ò﹏Ó)", "angry rage", "生氣", "mad", "furious", "暴怒", "氣噗噗");
        addSymbolic("(╬Ò﹏Ó)", "angry rage", "生氣", "mad", "furious", "暴怒", "氣噗噗");
        addSymbolic("(╬ಠ益ಠ)", "angry rage", "暴怒", "furious", "mad", "生氣");
        addSymbolic("(╬ﾟдﾟ)", "angry shocked", "生氣", "mad", "暴怒");
        addSymbolic("(ノಠ益ಠ)ノ", "angry rage", "暴怒", "mad", "furious", "生氣");
        addSymbolic("(╯°□°)╯", "angry throw", "生氣", "rage", "翻桌");
        addSymbolic("(`皿´)", "angry mad", "生氣", "rage", "暴怒");
        addSymbolic("(ง •̀_•́)ง", "fighting determined", "加油", "fight", "angry", "握拳", "生氣");
        addSymbolic("(ง'̀-'́)ง", "fighting angry", "生氣", "fight", "mad", "挑釁");
        addSymbolic("ᕦ(ò_óˇ)ᕤ", "flexing strong", "強壯", "muscle", "strong", "加油");
        addBounded(">:(", "angry mad", "生氣", "rage", "怒");
        addBounded(">:-(", "angry mad", "生氣", "rage", "怒");

        // 7. 震驚 / 驚訝 / 蛤 / 困惑
        addSymbolic("(ﾟДﾟ)", "shocked surprised", "震驚", "huh", "wtf", "驚訝", "蛤");
        addSymbolic("(°Д°)", "shocked surprised", "震驚", "huh", "驚訝", "蛤");
        addSymbolic("w(ﾟДﾟ)w", "shocked screaming", "驚恐", "shocked", "wtf", "震驚");
        addSymbolic("Σ(°△°|||)", "shocked horrified", "震驚", "shocked", "scared", "驚恐");
        addSymbolic("Σ(ﾟДﾟ)", "shocked surprised", "震驚", "shocked", "surprised", "驚訝");
        addSymbolic("Σ(っ °Д °;)っ", "shocked panic", "驚恐", "shocked", "panic", "震驚");
        addSymbolic("(O_O)", "shocked staring", "震驚", "surprised", "shocked", "驚訝");
        addSymbolic("(⊙_⊙)", "shocked staring", "震驚", "surprised", "confused", "蛤");
        addSymbolic("⊙_⊙", "shocked staring", "震驚", "surprised", "confused", "蛤");
        addSymbolic("(@_@)", "dizzy confused", "暈", "dizzy", "confused");
        addSymbolic("(°o°)", "surprised", "驚訝", "shocked", "pikachu");
        addSymbolic("(・_・?)", "confused question", "問號", "confused", "huh", "蛤");
        addSymbolic("(?_?)", "confused question", "問號", "confused", "huh", "蛤");
        addSymbolic("(o_O)", "confused eyebrow", "懷疑", "confused", "huh", "蛤");
        addSymbolic("(O_o)", "confused eyebrow", "懷疑", "confused", "huh", "蛤");
        addBounded("O_O", "shocked staring", "震驚", "surprised", "shocked");
        addBounded("o_O", "confused eyebrow", "懷疑", "confused", "huh", "蛤");
        addBounded("O_o", "confused eyebrow", "懷疑", "confused", "huh", "蛤");
        addBounded("?_?", "confused question", "問號", "confused", "huh", "蛤");
        addBounded("0_0", "shocked staring", "震驚", "surprised");

        // 8. 動物（貓／熊）與經典可愛表情
        addSymbolic("(=^・ω・^=)", "cat", "貓", "kitty", "cute cat", "貓咪", "喵");
        addSymbolic("(=^･ω･^=)", "cat", "貓", "kitty", "cute cat", "貓咪", "喵");
        addSymbolic("ฅ^•ﻌ•^ฅ", "cat", "貓", "kitty", "cute cat", "貓咪", "喵");
        addSymbolic("(=｀ω´=)", "angry cat", "貓", "cat", "smug cat", "貓咪");
        addSymbolic("(ΦωΦ)", "cat", "貓", "smug cat", "貓咪", "喵");
        addSymbolic("(*ΦωΦ*)", "cat", "貓", "cute cat", "貓咪", "喵");
        addSymbolic("(=ﾟωﾟ)ﾉ", "cat wave hello", "貓", "cat", "hello", "嗨");
        addSymbolic("(´・ω・`)", "cute awkward", "無奈", "cute", "cat", "尷尬", "可愛");
        addSymbolic("(´･ω･`)", "cute awkward", "無奈", "cute", "cat", "尷尬", "可愛");
        addSymbolic("(・ω・)", "cute cat", "可愛", "cat", "smile", "貓");
        addSymbolic("ʕ•ᴥ•ʔ", "bear", "熊", "cute bear", "小熊");
        addSymbolic("ʕ •ᴥ•ʔ", "bear", "熊", "cute bear", "小熊");
        addSymbolic("ʕ´•ᴥ•`ʔ", "bear", "熊", "cute bear", "小熊");
        addSymbolic("(／・ω・)／", "cheer cute", "開心", "cheer", "cute");

        // 9. 開心 / 大笑 / 撒花 / 慶祝 / 跳舞
        addSymbolic("ヽ(✿ﾟ▽ﾟ)ノ", "happy celebration", "開心", "excited", "party", "撒花", "慶祝");
        addSymbolic("(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "happy sparkles", "開心", "magic", "excited", "撒花");
        addSymbolic("(*ﾟ▽ﾟ*)", "happy excited", "開心", "excited", "smile");
        addSymbolic("(*^▽^*)", "happy smiling", "開心", "smile", "joy");
        addSymbolic("(≧▽≦)", "happy laughing", "大笑", "excited", "happy", "開心");
        addSymbolic("(^▽^)", "happy smiling", "開心", "smile", "happy");
        addSymbolic("(´∀｀)", "happy smiling", "開心", "smile", "relaxed");
        addSymbolic("(´▽｀)", "happy smiling", "開心", "smile", "relaxed");
        addSymbolic("(●'◡'●)", "happy cute", "微笑", "happy", "smile", "可愛");
        addSymbolic("\\(^o^)/", "happy cheer", "開心", "celebration", "hooray", "萬歲");
        addSymbolic("(^o^)", "happy smiling", "開心", "cheer", "smile");
        addSymbolic("(^_^)", "happy smiling", "微笑", "happy", "smile");
        addSymbolic("~(˘▾˘~)", "dancing happy", "跳舞", "dance", "vibing", "開心");
        addSymbolic("(~˘▾˘)~", "dancing happy", "跳舞", "dance", "vibing", "開心");
        addSymbolic("♪(´ε｀ )", "singing happy", "唱歌", "music", "whistling", "開心");
        addBounded("\\o/", "happy cheer", "開心", "celebration", "hooray");
        addBounded("^_^", "happy smiling", "微笑", "happy", "smile");
        addBounded("^^", "happy smiling", "微笑", "happy", "smile");
        addBounded("XD", "laughing xd", "笑死", "laughing", "lol", "大笑");
        addBounded("XDD", "laughing xd", "笑死", "laughing", "lol", "大笑");
        addBounded("XDDD", "laughing xd", "笑死", "laughing", "lol", "大笑");
        addBounded("uwu", "uwu cute", "可愛", "cute", "blush", "撒嬌");
        addBounded("OwO", "owo surprised cute", "驚訝", "cute", "what's this");

        // 10. 抱抱 / 愛心 / 害羞 / 眨眼 / 睡覺
        addSymbolic("(づ｡◕‿‿◕｡)づ", "hug love", "抱抱", "hug", "cute", "安慰");
        addSymbolic("(っ´▽`)っ", "hug happy", "抱抱", "hug", "cute");
        addSymbolic("(つ´∀`)つ", "hug happy", "抱抱", "hug", "cute");
        addSymbolic("(♥ω♥*)", "heart eyes love", "愛心眼", "love", "in love");
        addSymbolic("(*˘︶˘*).｡.:*♡", "happy love", "幸福", "love", "bliss");
        addSymbolic("(´ε｀ )♡", "kiss love", "飛吻", "kiss", "love");
        addSymbolic("(*/ω＼*)", "shy blushing", "害羞", "embarrassed", "blush");
        addSymbolic("(⁄ ⁄•⁄ω⁄•⁄ ⁄)", "shy blushing", "害羞", "blush", "embarrassed");
        addSymbolic("(〃∀〃)", "shy blushing", "害羞", "blush", "happy");
        addSymbolic("(●´ω｀●)", "blush cute", "害羞", "blush", "cute", "微笑");
        addSymbolic("(^_-)-☆", "wink star", "眨眼", "wink", "playful");
        addSymbolic("(ゝ∀･)", "wink playful", "眨眼", "wink", "playful");
        addSymbolic("(・ω<)", "wink cute", "眨眼", "wink", "cute", "吐舌");
        addSymbolic("(－_－) zzZ", "sleeping tired", "睡覺", "sleep", "tired");
        addSymbolic("(-.-)Zzz", "sleeping tired", "睡覺", "sleep", "tired");
        addSymbolic("(_ _)..ooOO", "sleeping tired", "睡覺", "sleep", "tired");
        addSymbolic("(¦3[▓▓]", "sleeping bed", "睡覺", "sleep", "tired", "躺平");

        // 11. 經典西式顏文字（嚴格字詞與網址邊界）
        addBounded("<3", "heart love", "愛心", "love", "heart");
        addBounded("</3", "broken heart", "心碎", "heartbreak", "sad");
        addBounded(":'(", "crying sad", "哭", "cry", "sad", "難過");
        addBounded(":-(", "sad", "難過", "frown", "sad");
        addBounded(":(", "sad", "難過", "frown", "sad");
        addBounded(":-D", "laughing happy", "大笑", "happy", "grin");
        addBounded(":D", "laughing happy", "大笑", "happy", "grin");
        addBounded(":-)", "happy smiling", "微笑", "smile", "happy");
        addBounded(":)", "happy smiling", "微笑", "smile", "happy");
        addBounded(":-P", "tongue playful", "吐舌", "silly", "playful");
        addBounded(":P", "tongue playful", "吐舌", "silly", "playful");
        addBounded(";P", "wink tongue", "吐舌", "wink", "playful");
        addBounded(";-)", "wink", "眨眼", "wink", "playful");
        addBounded(";)", "wink", "眨眼", "wink", "playful");
        addBounded(":-O", "surprised shocked", "驚訝", "shocked", "surprised");
        addBounded(":O", "surprised shocked", "驚訝", "shocked", "surprised");
        addBounded(":3", "cat cute", "貓", "cat", "cute", "喵");
        addBounded(">_<", "frustrated awkward", "尷尬", "embarrassed", "pain", "崩潰");

        SORTED_SYMBOLIC_KEYS = SYMBOLIC_CATALOG.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
        SORTED_BOUNDED_KEYS = BOUNDED_CATALOG.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
    }

    private KaomojiCatalog() {}

    private static void addSymbolic(String kaomoji, String en, String zh, String... aliases) {
        String key = canonicalKey(kaomoji);
        if (!key.isEmpty()) SYMBOLIC_CATALOG.putIfAbsent(key, new KaomojiEntry(en, zh, List.of(aliases)));
    }

    private static void addBounded(String kaomoji, String en, String zh, String... aliases) {
        String key = canonicalKey(kaomoji);
        if (!key.isEmpty()) BOUNDED_CATALOG.putIfAbsent(key, new KaomojiEntry(en, zh, List.of(aliases)));
    }

    /** 統一 NFKC、小寫與連續空白折疊，確保與 QueryText.clean() 後的字串完全一致。 */
    public static String canonicalKey(String raw) {
        if (raw == null) return "";
        String n = Normalizer.normalize(raw, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return MULTI_SPACE.matcher(n).replaceAll(" ").strip();
    }

    public static boolean hasKaomoji(String text) {
        if (text == null || text.isBlank()) return false;
        for (Segment seg : segment(text)) {
            if (seg.kaomoji()) return true;
        }
        return false;
    }

    /**
     * 將查詢切分為「一般文字」與「完整保留的顏文字」區段（例如 {@code "白貓 (╯°□°）╯︵ ┻━┻ 😭"} →
     * {@code [文字("白貓"), 顏文字("(╯°□°)╯( ┻━┻"), 文字("😭")]}），供搜尋轉譯與排序概念擴充共用。
     */
    public static List<Segment> segment(String text) {
        if (text == null || text.isBlank()) return List.of();
        String nfkc = MULTI_SPACE.matcher(Normalizer.normalize(text, Normalizer.Form.NFKC)).replaceAll(" ").strip();
        if (nfkc.isEmpty()) return List.of();
        String norm = nfkc.toLowerCase(Locale.ROOT);
        boolean sameLen = nfkc.length() == norm.length();

        int len = norm.length();
        List<Segment> out = new ArrayList<>();
        StringBuilder plain = new StringBuilder();
        boolean hasAsciiContext = HAS_ASCII_WORD.matcher(norm).find();
        boolean foundAny = false;
        int i = 0;
        while (i < len) {
            // 1. 優先比對多字元符號型顏文字（最長優先，可與中文字直接相鄰）
            String matchedSym = matchAt(norm, i, SORTED_SYMBOLIC_KEYS, false);
            if (matchedSym != null) {
                flushPlain(plain, out);
                out.add(new Segment(matchedSym, true, SYMBOLIC_CATALOG.get(matchedSym)));
                foundAny = true;
                i += matchedSym.length();
                continue;
            }
            // 2. 比對需詞／網址邊界的西式或網路表情詞（如 QAQ、orz、XD、:D、:3、-_-）
            String matchedBnd = matchAt(norm, i, SORTED_BOUNDED_KEYS, true);
            if (matchedBnd != null) {
                flushPlain(plain, out);
                out.add(new Segment(matchedBnd, true, BOUNDED_CATALOG.get(matchedBnd)));
                foundAny = true;
                i += matchedBnd.length();
                continue;
            }
            // 2b. 台灣常見無言符號「==」：僅在整句為「==」或搭配中文語境時視為顏文字，避免誤傷「java == equals」
            if (!hasAsciiContext && norm.startsWith("==", i) && hasBoundedEdges(norm, i, i + 2)) {
                flushPlain(plain, out);
                out.add(new Segment("==", true, new KaomojiEntry("speechless deadpan", "無言", List.of("unamused", "傻眼"))));
                foundAny = true;
                i += 2;
                continue;
            }
            // 3. 未收錄之括號顏文字結構偵測（從當前位置錨定比對，避免誤傷一般中英文括號文字）
            Segment structural = matchStructuralAt(norm, i);
            if (structural != null) {
                flushPlain(plain, out);
                out.add(structural);
                foundAny = true;
                i += structural.text().length();
                continue;
            }
            plain.append(sameLen ? nfkc.charAt(i) : norm.charAt(i));
            i++;
        }
        if (!foundAny) return List.of(new Segment(nfkc, false, null));
        flushPlain(plain, out);
        return out;
    }

    private static void flushPlain(StringBuilder plain, List<Segment> out) {
        if (!plain.isEmpty()) {
            String s = plain.toString().strip();
            if (!s.isEmpty()) out.add(new Segment(s, false, null));
            plain.setLength(0);
        }
    }

    private static String matchAt(String text, int pos, List<String> keys, boolean requireBounds) {
        for (String key : keys) {
            if (text.startsWith(key, pos)) {
                if (!requireBounds || hasBoundedEdges(text, pos, pos + key.length())) {
                    return key;
                }
            }
        }
        return null;
    }

    private static boolean hasBoundedEdges(String text, int start, int end) {
        if (start > 0 && isTightWordOrUrlChar(text.codePointBefore(start))) return false;
        if (end < text.length() && isTightWordOrUrlChar(text.codePointAt(end))) return false;
        return true;
    }

    /** 避免把網址（http://）、時間（10:30）、冒號權重（cat:2、Re:Zero）、英文單字或程式碼片段誤切成西式表情。 */
    private static boolean isTightWordOrUrlChar(int cp) {
        if (Character.isLetterOrDigit(cp)) {
            // 允許漢字直接鄰接表情（例如「白貓QAQ」、「難過T_T」），但拉丁／數字必須有邊界
            return Character.UnicodeScript.of(cp) != Character.UnicodeScript.HAN;
        }
        return cp == '_' || cp == ':' || cp == '/' || cp == '\\' || cp == '=' || cp == '<' || cp == '>';
    }

    private static Segment matchStructuralAt(String text, int pos) {
        char ch = text.charAt(pos);
        // 快速前置過濾：只有開頭可能是括號或顏文字手臂才啟動正規式，維持 O(n) 效能
        if (ch != '(' && "ヽヾノﾉ╯つづっงฅლσw\\/¯\u0304".indexOf(ch) < 0) return null;
        Matcher m = STRUCTURAL_KAOMOJI.matcher(text);
        m.region(pos, text.length());
        if (!m.lookingAt()) return null;
        String cand = m.group();
        int open = cand.indexOf('(');
        int close = cand.lastIndexOf(')');
        if (open < 0 || close <= open + 1) return null;
        String inner = cand.substring(open + 1, close).strip();
        if (!looksLikeStructuralKaomoji(cand, inner)) return null;
        return new Segment(cand, true, classifyStructural(cand));
    }

    private static boolean looksLikeStructuralKaomoji(String full, String inner) {
        if (inner.length() < 2) return false;
        // 一般英文單字或中文片語括號（如 (cat)、(meme)、(梗圖)）絕非顏文字
        if (ASCII_THREE_LETTERS.matcher(inner).find()) return false;
        if (NON_KAOMOJI_HAN.matcher(inner).find()) return false;
        // 若內含強顏文字特徵字元（如 ω、д、Д、ಥ、╬、╯、┻、ᴥ、∀、▽、°、・ 等），幾乎必為顏文字
        for (int i = 0; i < full.length(); i++) {
            if (STRONG_CUES.indexOf(full.charAt(i)) >= 0) return true;
        }
        // 對稱純 ASCII 表情（例如 (^_^)、(>_<)、(;_;)、(o_o)、(t_t)、(q_q)）
        if (inner.length() >= 3 && inner.length() <= 7) {
            char first = inner.charAt(0);
            char last = inner.charAt(inner.length() - 1);
            boolean hasMouth = inner.indexOf('_') >= 0 || inner.indexOf('.') >= 0 || inner.indexOf('-') >= 0
                    || inner.indexOf('o') >= 0 || inner.indexOf('v') >= 0;
            boolean symmetricEyes = (first == last && "^;tqox*@-=".indexOf(first) >= 0)
                    || (first == '>' && last == '<') || (first == '<' && last == '>');
            if (hasMouth && symmetricEyes) return true;
        }
        return false;
    }

    private static KaomojiEntry classifyStructural(String full) {
        if (full.indexOf('┻') >= 0) {
            return new KaomojiEntry("table flip angry", "翻桌", List.of("flip table", "rage", "生氣", "掀桌"));
        }
        if (full.indexOf('┬') >= 0) {
            return new KaomojiEntry("put table back calm", "放回桌子", List.of("calm", "table"));
        }
        if (containsAny(full, "╬益皿òóงಠ")) {
            return new KaomojiEntry("angry rage", "生氣", List.of("mad", "angry", "暴怒"));
        }
        if (containsAny(full, "ಥ╥π;︿") || (full.indexOf('д') >= 0 && containsAny(full, ";´\u0301つಥ"))
                || full.contains("t_t") || full.contains("q_q")) {
            return new KaomojiEntry("crying sad", "哭", List.of("cry", "sad", "難過", "委屈"));
        }
        if (containsAny(full, "σд⊙〇") || full.startsWith("w(")) {
            return new KaomojiEntry("shocked surprised", "震驚", List.of("shocked", "huh", "驚訝", "蛤"));
        }
        if (containsAny(full, "♥♡ε〃⁄")) {
            return new KaomojiEntry("love blush", "愛心", List.of("love", "blush", "害羞", "可愛"));
        }
        if (containsAny(full, "ᴥ")) {
            return new KaomojiEntry("bear", "熊", List.of("cute bear", "小熊"));
        }
        if (containsAny(full, "ฅﻌعφ") || full.contains("=^")) {
            return new KaomojiEntry("cat", "貓", List.of("kitty", "cute cat", "貓咪"));
        }
        if (containsAny(full, "づっつ")) {
            return new KaomojiEntry("hug cute", "抱抱", List.of("hug", "comfort"));
        }
        if (containsAny(full, "∀▽≧◕✿✧ヮ◡♪^")) {
            return new KaomojiEntry("happy smiling", "開心", List.of("happy", "smile", "cute"));
        }
        if (containsAny(full, "¬눈ェ¯\u0304") || full.contains("-_-")) {
            return new KaomojiEntry("speechless awkward", "無言", List.of("deadpan", "awkward", "尷尬"));
        }
        if (full.indexOf('ω') >= 0) {
            return new KaomojiEntry("cute smile", "可愛", List.of("cute", "cat", "微笑"));
        }
        return new KaomojiEntry("kaomoji reaction", "表情", List.of("reaction", "face", "梗圖"));
    }

    private static boolean containsAny(String text, String chars) {
        for (int i = 0; i < chars.length(); i++) {
            if (text.indexOf(chars.charAt(i)) >= 0) return true;
        }
        return false;
    }

    /** 查詢單一顏文字語意條目。 */
    public static Optional<KaomojiEntry> lookup(String kaomoji) {
        if (kaomoji == null || kaomoji.isBlank()) return Optional.empty();
        String key = canonicalKey(kaomoji);
        KaomojiEntry exact = SYMBOLIC_CATALOG.get(key);
        if (exact != null) return Optional.of(exact);
        KaomojiEntry bounded = BOUNDED_CATALOG.get(key);
        if (bounded != null) return Optional.of(bounded);
        if ("==".equals(key)) {
            return Optional.of(new KaomojiEntry("speechless deadpan", "無言", List.of("unamused", "傻眼")));
        }
        Segment structural = matchStructuralAt(key, 0);
        if (structural != null && structural.text().length() == key.length()) {
            return Optional.of(structural.entry());
        }
        return Optional.empty();
    }

    /** 取得單一顏文字的所有中英與別名變體（供 ImageRanker 概念擴充打分）。 */
    public static List<String> variantsFor(String kaomoji) {
        Optional<KaomojiEntry> opt = lookup(kaomoji);
        if (opt.isEmpty()) return List.of();
        KaomojiEntry e = opt.get();
        Set<String> out = new LinkedHashSet<>();
        if (!e.en().isBlank()) {
            out.add(KeywordCounter.normalize(e.en()));
            for (String w : e.en().split("\\s+")) {
                if (w.length() >= 2) out.add(KeywordCounter.normalize(w));
            }
        }
        if (!e.zh().isBlank()) out.add(KeywordCounter.normalize(e.zh()));
        for (String a : e.aliases()) {
            String norm = KeywordCounter.normalize(a);
            if (!norm.isEmpty()) out.add(norm);
        }
        out.removeIf(String::isEmpty);
        return List.copyOf(out);
    }

    /** 供 /pages 與 /sites 自動拆詞使用：把顏文字轉成可直接對真實網頁計分的語意關鍵字。 */
    public static List<String> semanticKeywordsFor(String kaomoji, boolean preferZh) {
        Optional<KaomojiEntry> opt = lookup(kaomoji);
        if (opt.isEmpty()) return List.of(kaomoji);
        KaomojiEntry e = opt.get();
        String chosen = (preferZh && !e.zh().isBlank()) ? e.zh() : e.en();
        if (chosen.isBlank()) return List.of(kaomoji);
        List<String> out = new ArrayList<>();
        for (String part : chosen.split("\\s+")) {
            if (!part.isBlank()) out.add(part);
        }
        return out.isEmpty() ? List.of(kaomoji) : out;
    }

    /** 依非顏文字區段判斷查詢語境是否偏繁中（避免顏文字中的 益／一／ツ 誤判語系）。 */
    public static boolean preferZhForSegments(List<Segment> segments) {
        StringBuilder plain = new StringBuilder();
        for (Segment seg : segments) {
            if (!seg.kaomoji()) plain.append(seg.text()).append(' ');
        }
        String p = plain.toString();
        return SitePolicy.HAS_HAN.matcher(p).find() && !SitePolicy.HAS_KANA.matcher(p).find();
    }

    /** 將單一顏文字區段轉譯為搜尋字串（不含顏文字則回傳原字串）。 */
    public static String toSearchQuery(String query) {
        if (query == null || query.isBlank()) return "";
        List<Segment> segments = segment(query);
        if (segments.stream().noneMatch(Segment::kaomoji)) return query;
        boolean preferZh = preferZhForSegments(segments);
        Set<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (Segment seg : segments) {
            if (seg.kaomoji()) {
                KaomojiEntry e = seg.entry();
                String mapped = (preferZh && !e.zh().isBlank()) ? e.zh() : e.en();
                if (mapped.isBlank()) mapped = e.en();
                for (String part : mapped.split("\\s+")) {
                    String norm = part.toLowerCase(Locale.ROOT);
                    if (!part.isBlank() && seen.add(norm)) out.add(part);
                }
            } else {
                for (String part : seg.text().split("\\s+")) {
                    String norm = part.toLowerCase(Locale.ROOT);
                    if (!part.isBlank() && seen.add(norm)) out.add(part);
                }
            }
        }
        String joined = String.join(" ", out).strip();
        if (joined.isEmpty()) return query;
        if (joined.codePointCount(0, joined.length()) > 300) {
            joined = joined.substring(0, joined.offsetByCodePoints(0, 300));
        }
        return joined;
    }
}
