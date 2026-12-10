package tw.edu.nccu.memedetective.ranking;

import java.text.Normalizer;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 計算關鍵字在文字中的實際出現次數（Stage 0）。
 *
 * <p>規則：
 * <ul>
 *   <li>文字與關鍵字都先做 Unicode NFKC 正規化、去除阿拉伯文母音符號（harakat）、轉小寫，並把連續空白合併成一個空白。</li>
 *   <li>空格分詞文字（拉丁含變音、西里爾、希臘、阿拉伯、希伯來等，例如 cat、café、кот、قط）需符合 Unicode 字詞邊界，
 *       避免「cat」算到「category」或「кот」算到「которая」。</li>
 *   <li>無空格文字（漢字、假名、泰文等）使用不重疊的子字串計數；單字韓文（如 짤）另防範誤中三字以上詞幹（如 짤막한）。</li>
 * </ul>
 */
public final class KeywordCounter {
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern ARABIC_DIACRITICS = Pattern.compile("[\\u064B-\\u065F\\u0670\\u0640]");
    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    /** 空格分詞的字母語系（含英歐重音、西里爾、希臘、阿拉伯、希伯來與數字），需套用 Unicode 字詞邊界。 */
    private static final Pattern SPACE_DELIMITED_WORD = Pattern.compile(
            "[\\p{IsLatin}\\p{IsCyrillic}\\p{IsGreek}\\p{IsArabic}\\p{IsHebrew}0-9]"
                    + "[\\p{IsLatin}\\p{IsCyrillic}\\p{IsGreek}\\p{IsArabic}\\p{IsHebrew}\\p{Mn}0-9 '\\-]*");
    private static final int MAX_PATTERN_CACHE = 512;
    private static final ConcurrentHashMap<String, Pattern> PATTERN_CACHE = new ConcurrentHashMap<>();
    private static final String TRAD_CHARS =
            "圖貓問號臉驚訝發瘋潰厭貼網紅動畫龍魚鳥雞豬馬頭淚氣愛樂壞醜窮錢買賣學國臺灣語說話聽見覺讓給變開關門間時機電腦視頻體實況戲劇場邊緣過還這進選連運經結絕總綠藍黃雙難離雲靈飛飯飲餓麵點齊齒龜嚴厲責誰錯對認識記論評證詞譯讀寫轉輕車軍戰殺毀滅燒燈煙燙濕滾滿漢沒決準涼減凍衝擊創剛別劍勞勢勵區醫華單衛卻廠廳壓歷參葉嗎嚇響啞嘆噴團園圍圓塊報聲處備夠夢獎奮媽娛寬寶寵專尋導層歲島師帶幫幣廣應廢異棄張強彈當錄徹復態懷懶戀慘搶擔據擠擴擺擾攝攤數敵斷無舊暫暈書會術條來楊構槍樣標權歡歸殘溫漲潛澤濟營爛爭爺爾牆狀獨獄獅獻獸現環產癡盡監盤眾睜確碼磚禮禍種稱積穩競筆節範築簡簽籃籠類緊約級紀紙紛細終組統絲綁綜維線練編縮縱績織繞繪繼續罰罵罷羅義習聯聰職脈脫腳腸膠膚膽臟臨與興舉艦艱艷藝莊萬蔥蓋蓮藥蘇蘋蘭蘿虛虧蝦蟻蟲蠻補裝裡製褲襪襯襲規覽觀觸訂計訊討訓設許訴詢試詩該詳誇誠誤課調談請謎謝議護讚豈豐貝負財貧貨貪貴費賀資質賬賭賴賺賽贊贈贏趕躍蹤軀軌軟較載輔輛輝輩輪輯輸轟辦辭辯農遞遊達違遙遠適遺鄰鄉郵釋針釣鈴銀銅鋒銷鋪錦鍋鍵鍾鍛鎖鎮鏡鐘鐵鑑鑽長閃閉閒悶閣閱隊陽陰陳陸際險隨隱隻雜霧靜韓頁頂項順須預頑頓領題額顏願顧顯風飄飾飽餅養餘館駁駐駕駛騎騙騷驅驕驗髮鬆鬧鬱魯鮮鯨鳴鴨鴻鵝鷹鹽麗麥黨齡";
    private static final String SIMP_CHARS =
            "图猫问号脸惊讶发疯溃厌贴网红动画龙鱼鸟鸡猪马头泪气爱乐坏丑穷钱买卖学国台湾语说话听见觉让给变开关门间时机电脑视频体实况戏剧场边缘过还这进选连运经结绝总绿蓝黄双难离云灵飞饭饮饿面点齐齿龟严厉责谁错对认识记论评证词译读写转轻车军战杀毁灭烧灯烟烫湿滚满汉没决准凉减冻冲击创刚别剑劳势励区医华单卫却厂厅压历参叶吗吓响哑叹喷团园围圆块报声处备够梦奖奋妈娱宽宝宠专寻导层岁岛师带帮币广应废异弃张强弹当录彻复态怀懒恋惨抢担据挤扩摆扰摄摊数敌断无旧暂晕书会术条来杨构枪样标权欢归残温涨潜泽济营烂争爷尔墙状独狱狮献兽现环产痴尽监盘众睁确码砖礼祸种称积稳竞笔节范筑简签篮笼类紧约级纪纸纷细终组统丝绑综维线练编缩纵绩织绕绘继续罚骂罢罗义习联聪职脉脱脚肠胶肤胆脏临与兴举舰艰艳艺庄万葱盖莲药苏苹兰萝虚亏虾蚁虫蛮补装里制裤袜衬袭规览观触订计讯讨训设许诉询试诗该详夸诚误课调谈请谜谢议护赞岂丰贝负财贫货贪贵费贺资质账赌赖赚赛赞赠赢赶跃踪躯轨软较载辅辆辉辈轮辑输轰办辞辩农递游达违遥远适遗邻乡邮释针钓铃银铜锋销铺锦锅键钟锻锁镇镜钟铁鉴钻长闪闭闲闷阁阅队阳阴陈陆际险随隐只杂雾静韩页顶项顺须预顽顿领题额颜愿顾显风飘饰饱饼养余馆驳驻驾驶骑骗骚驱骄验发松闹郁鲁鲜鲸鸣鸭鸿鹅鹰盐丽麦党龄";
    private static final java.util.Map<Character, Character> TRAD_TO_SIMP = buildTradToSimp();

    private static java.util.Map<Character, Character> buildTradToSimp() {
        java.util.Map<Character, Character> m = new java.util.HashMap<>(TRAD_CHARS.length() * 2);
        for (int i = 0; i < TRAD_CHARS.length(); i++) {
            m.put(TRAD_CHARS.charAt(i), SIMP_CHARS.charAt(i));
        }
        return java.util.Map.copyOf(m);
    }

    private KeywordCounter() {}

    /** 將常見繁體漢字折疊為對應簡體字形（如 清明上河圖 → 清明上河图、白貓 → 白猫），供繁簡雙向互通比對。 */
    public static String foldTradToSimp(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = null;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            Character mapped = TRAD_TO_SIMP.get(c);
            if (mapped != null) {
                if (sb == null) {
                    sb = new StringBuilder(s.length());
                    sb.append(s, 0, i);
                }
                sb.append(mapped);
            } else if (sb != null) {
                sb.append(c);
            }
        }
        return sb == null ? s : sb.toString();
    }

    public static String normalize(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFKC);
        n = ARABIC_DIACRITICS.matcher(n).replaceAll("");
        n = n.toLowerCase(Locale.ROOT);
        return WHITESPACE.matcher(n).replaceAll(" ").strip();
    }

    /** 去除拉丁重音／變音符號（如 Pokémon → pokemon、drôle → drole、über → uber、straße → strasse），供彈性變體比對。 */
    public static String foldDiacritics(String s) {
        if (s == null || s.isEmpty()) return "";
        String norm = normalize(s).replace("ß", "ss");
        String decomposed = Normalizer.normalize(norm, Normalizer.Form.NFD);
        return COMBINING_MARKS.matcher(decomposed).replaceAll("");
    }

    /** 將日文片假名轉為平假名（如 ネコ → ねこ），供日文平片假名互通比對。 */
    public static String kanaToHiragana(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '\u30A1' && c <= '\u30F6') sb.append((char) (c - 0x60));
            else sb.append(c);
        }
        return sb.toString();
    }

    private static Pattern cachedBoundaryPattern(String key, String regex) {
        Pattern p = PATTERN_CACHE.get(key);
        if (p != null) return p;
        if (PATTERN_CACHE.size() >= MAX_PATTERN_CACHE) PATTERN_CACHE.clear();
        Pattern compiled = Pattern.compile(regex);
        PATTERN_CACHE.put(key, compiled);
        return compiled;
    }

    /** text 需已經過 {@link #normalize(String)}，方便多個關鍵字重複使用同一份文字。 */
    public static int countNormalized(String normalizedText, String term) {
        String t = normalize(term);
        if (t.isEmpty() || normalizedText.isEmpty()) return 0;
        if (SPACE_DELIMITED_WORD.matcher(t).matches()) {
            Pattern p = cachedBoundaryPattern("B:" + t, "(?<![\\p{L}\\p{N}])" + Pattern.quote(t) + "(?![\\p{L}\\p{N}])");
            Matcher m = p.matcher(normalizedText);
            int count = 0;
            while (m.find()) count++;
            return count;
        }
        // 單音節韓文（如 짤、밈）：允許獨立出現或接 1 字助詞／常見雙字複合詞（如 짤방、짤이），但避免誤中三字以上詞幹（如 짤막한）
        if (t.length() == 1 && Character.UnicodeScript.of(t.charAt(0)) == Character.UnicodeScript.HANGUL) {
            Pattern p = cachedBoundaryPattern("K1:" + t, "(?<![\\p{IsHangul}])" + Pattern.quote(t) + "(?![\\p{IsHangul}]{2,})");
            Matcher m = p.matcher(normalizedText);
            int count = 0;
            while (m.find()) count++;
            return count;
        }
        int count = 0;
        int from = 0;
        while (true) {
            int idx = normalizedText.indexOf(t, from);
            if (idx < 0) return count;
            count++;
            from = idx + t.length();
        }
    }

    public static int count(String text, String term) {
        return countNormalized(normalize(text), term);
    }
}
