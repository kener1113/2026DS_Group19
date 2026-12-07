package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stage 4：從排名前面的網頁推導相關關鍵字。
 *
 * <p>想法：真正相關的詞會「在多個高分網頁都出現，但在低分網頁比較少出現」。
 * 對每個候選詞算 df（出現在幾個「網站」），用 HashMap 統計：
 * <pre>score = df_top / |前段網站| − df_rest / |其餘網站|</pre>
 * 同分再比在前段出現的總次數。只在一個網站出現的詞不列入（避免網站選單、按鈕等樣板文字）。
 *
 * <p>候選詞：英文單字（非停用詞）與相鄰兩個英文單字；
 * 中文取連續漢字的 2～4 字片段，再去掉「被更長片段完全涵蓋」的短片段（df 相同時留長的）。
 */
public final class RelatedTermExtractor {
    private RelatedTermExtractor() {}

    /** topDf／restDf 是「網站數」：同一個網站的多個網頁只算一次。 */
    public record RelatedTerm(String term, int topDf, int restDf, int topCount, double score) {}

    /** 一個網頁：所屬網站（host）與可見文字。 */
    public record Doc(String host, String text) {}

    /**
     * 多語系單字匹配（各自獨立腳本，避免切斷帶重音歐語字或跨腳本誤拼）：
     * 拉丁（含法德西重音）、西里爾（俄）、希臘、阿拉伯、韓文（≥2 字）、日文片假名／平假名（≥2 字）。
     */
    private static final Pattern WORD = Pattern.compile(
            "[\\p{IsLatin}][\\p{IsLatin}\\p{Mn}0-9'\\-]+"
                    + "|[\\p{IsCyrillic}][\\p{IsCyrillic}0-9'\\-]+"
                    + "|[\\p{IsGreek}][\\p{IsGreek}0-9'\\-]+"
                    + "|[\\p{IsArabic}][\\p{IsArabic}\\p{Mn}0-9]+"
                    + "|[\\p{IsHangul}]{2,}"
                    + "|[\\p{IsKatakana}ー]{2,}"
                    + "|[\\p{IsHiragana}]{2,}");
    private static final Pattern HAN = Pattern.compile("\\p{IsHan}{2,}");
    /** 中文片段開頭或結尾若是這些虛字，多半跨了詞的邊界。 */
    private static final String CJK_EDGE = "的了是在和與也就都而及或之這那一不有我你他她它們個為到被把讓給從對很又再還要會能可以於其此";
    static final Set<String> STOPWORDS = Set.copyOf(List.of(
            "is", "in", "on", "at", "to", "of", "by", "an", "as", "it", "be", "or", "if", "we", "he", "me", "my", "no",
            "so", "up", "do", "us", "am", "go", "ok", "vs", "id", "re", "ll", "ve", "s", "t", "a", "i",
            "the", "and", "for", "are", "was", "were", "but", "not", "you", "your", "with", "this", "that", "these", "those",
            "from", "have", "has", "had", "will", "would", "can", "could", "should", "all", "any", "more", "most", "some",
            "what", "when", "where", "which", "who", "why", "how", "about", "into", "out", "over", "than", "then", "there",
            "their", "they", "them", "its", "our", "his", "her", "she", "him", "one", "two", "also", "just", "only", "very",
            "like", "get", "got", "here", "been", "being", "did", "does", "doing", "each", "other", "such", "own", "same",
            "many", "much", "may", "might", "use", "used", "new", "via", "per", "www", "com", "http", "https", "html",
            "login", "sign", "log", "menu", "home", "search", "share", "cookie", "cookies", "privacy", "policy", "terms",
            "copyright", "rights", "reserved", "click", "read", "view", "next", "previous", "prev", "page", "post", "posts",
            "comment", "comments", "reply", "follow", "subscribe", "download", "upload", "account", "advertisement",
            // 跨語系網站常見社群分享按鈕與介面樣板字（實測俄／韓頁出現 facebook、pinterest、twitter、sns、keyboard 等）
            "facebook", "twitter", "pinterest", "tumblr", "instagram", "tiktok", "youtube", "whatsapp", "reddit",
            "linkedin", "telegram", "sns", "keyboard", "embed", "link", "links", "button", "copy", "paste",
            "file", "files", "left", "right", "top", "bottom", "skip", "toggle", "loading", "save", "report",
            // 實測（this is fine meme）出現的一般用字：描述性很弱，換成任何主題都會出現
            "perfectly", "captures", "capture", "became", "become", "becomes", "life", "simple", "while", "core", "everyday",
            "people", "time", "times", "way", "ways", "thing", "things", "something", "anything", "everything", "really",
            "even", "still", "well", "make", "makes", "made", "know", "known", "see", "seen", "say", "says", "said",
            "first", "last", "best", "good", "great", "often", "always", "never", "every", "around", "through", "after",
            "before", "because", "though", "although", "without", "within", "between", "under", "again", "back", "now",
            "today", "year", "years", "day", "days", "online", "internet", "video", "videos", "image", "images", "photo",
            "photos", "close", "open", "pro", "free", "less", "show", "shows", "find", "help", "need", "want",
            "take", "takes", "look", "looks", "come", "comes", "going", "using", "include", "includes", "including",
            // 法文停用詞
            "le", "la", "les", "de", "du", "des", "et", "en", "ou", "où", "un", "une", "pour", "par", "sur", "avec",
            "dans", "est", "sont", "que", "qui", "pas", "plus", "tout", "tous", "aux", "au", "ce", "cette", "ces",
            "son", "sa", "ses", "nos", "vos", "leur", "leurs", "mais", "comme", "voir", "aussi", "très", "être", "avoir",
            "vous", "nous", "ça", "ca", "blog",
            // 西文停用詞
            "el", "los", "las", "del", "por", "para", "con", "se", "su", "sus", "al", "lo", "como", "más", "mas",
            "pero", "sin", "sobre", "entre", "este", "esta", "estos", "estas", "ese", "esa", "muy", "todo", "todos",
            "una", "uno", "unos", "unas", "son", "fue", "ser", "hay", "ver", "aquí", "aqui", "gratis",
            // 德文停用詞
            "der", "die", "das", "und", "zu", "den", "von", "mit", "ist", "sind", "für", "auf", "ein", "eine", "einen",
            "einem", "einer", "im", "nicht", "als", "auch", "es", "sich", "bei", "dem", "des", "wie", "oder", "aber",
            "aus", "noch", "nur", "mehr", "sehr", "kann", "wird", "war", "haben", "werden", "alle",
            // 俄文停用詞
            "не", "на", "со", "что", "это", "как", "по", "но", "из", "за", "от", "для", "об", "до", "же", "бы", "то",
            "все", "всё", "он", "она", "они", "мы", "вы", "его", "её", "их", "или", "если", "при", "так", "уже", "еще",
            "ещё", "быть", "можно", "чтобы", "только", "даже", "когда", "очень", "этот", "эта", "эти", "того", "создать", "также",
            // 日文平假名常見虛詞／接尾詞
            "これ", "それ", "あれ", "ここ", "そこ", "ため", "こと", "もの", "よう", "から", "まで", "ので", "けど",
            "です", "ます", "ました", "して", "いる", "ある", "なる", "できる", "ない", "する", "れる", "られる",
            "について", "という", "として", "による", "における", "では", "には", "とは", "など", "また", "もっと",
            "のある", "でよく", "よく",
            // 韓文常見虛詞／介面字
            "그리고", "하지만", "그러나", "그래서", "또는", "있는", "없는", "하는", "되는", "이런", "그런", "저런",
            "여기", "거기", "저기", "모두", "아주", "정말", "너무", "그냥", "다시", "더보기", "로그인", "회원가입", "검색",
            "주세요", "됩니다", "바로", "위에"));

    /**
     * 中文網站介面常用字。以網站為單位計數只能排除「單一網站」的選單；
     * 這些詞多個中文網站都有（實測：使用、搜尋、內容、標籤、聯絡、更多、資源、素材、專門），所以直接列為停用詞。
     */
    static final Set<String> CJK_STOPWORDS = Set.copyOf(List.of(
            "使用", "搜尋", "搜索", "內容", "標籤", "聯絡", "聯繫", "更多", "資源", "素材", "專門", "遊戲", "創作", "網友",
            "部落", "首頁", "登入", "登出", "註冊", "分享", "留言", "會員", "關於", "隱私", "政策", "版權", "所有", "相關",
            "文章", "熱門", "最新", "推薦", "分類", "全部", "取消", "升級", "下載", "上傳", "影片", "圖片", "新聞", "服務",
            "條款", "訂閱", "追蹤", "廣告", "線上", "免費", "作者", "網站", "頁面", "閱讀", "點擊", "查看", "編輯", "回覆",
            "設定", "帳號", "密碼", "客服", "時間", "今天", "日期", "活動", "專區", "排行", "社群", "粉絲", "官方", "介紹",
            "提供", "工具", "製作", "產生", "產生器", "生成", "網路", "平台", "討論", "看板", "收藏", "喜歡", "按讚", "通知",
            "目前", "可以", "如果", "因為", "所以", "但是", "這個", "那個", "什麼", "怎麼", "大家", "自己", "已經", "就是",
            // 中文字典／成語典／百科樣板詞（避免查成語或單字時相關詞被字典用語污染）
            "辭典", "字典", "釋義", "注音", "部首", "筆順", "造句", "近義詞", "反義詞", "出處", "典故",
            "成語典", "萌典", "漢典", "例句", "解釋", "詞條", "字音", "字義", "拼音", "百科", "教育百科"));

    /**
     * @param top        排名前面的網頁
     * @param rest       其餘（排名較後）的網頁，可為空
     * @param queryTerms 查詢本身的詞，結果中不會出現（也不會出現包含它們的詞）
     *
     * <p>以「網站」而不是「網頁」計數：實測時前段網頁常來自同一個網站，
     * 網站的選單、按鈕文字（取消、全部、升級…）會在每一頁都出現而被誤認為相關詞。
     * 改成至少要在 2 個不同網站出現，這類網站樣板文字就會自然消失。
     */
    public static List<RelatedTerm> extract(List<Doc> top, List<Doc> rest, Collection<String> queryTerms, int limit) {
        Set<String> query = new HashSet<>();
        for (String q : queryTerms) {
            String n = KeywordCounter.normalize(q).strip();
            if (!n.isEmpty()) query.add(n);
        }
        Map<String, Map<String, Integer>> topHosts = byHost(top, query);
        Map<String, Map<String, Integer>> restHosts = byHost(rest, query);
        restHosts.keySet().removeAll(topHosts.keySet());
        if (topHosts.size() < MIN_HOSTS) return List.of();
        Map<String, int[]> topStats = stats(topHosts);   // term → [網站數, 總次數]
        Map<String, int[]> restStats = stats(restHosts);

        int minDf = MIN_HOSTS;
        // 較短的詞若被更長的候選詞包含、而且出現的網站數一樣，代表它只是長詞的一部分（「七彩」vs「七彩背景」）。
        // 先把每個候選詞的所有子詞登記「被包含時的最大 df」，避免兩兩比對。
        Map<String, Integer> coveredDf = new HashMap<>();
        for (var e : topStats.entrySet()) {
            if (e.getValue()[0] < minDf || overlapsQuery(e.getKey(), query) || CJK_STOPWORDS.contains(e.getKey())) continue;
            for (String part : parts(e.getKey())) coveredDf.merge(part, e.getValue()[0], Math::max);
        }
        List<RelatedTerm> out = new ArrayList<>();
        for (var e : topStats.entrySet()) {
            String term = e.getKey();
            int df = e.getValue()[0];
            if (df < minDf || overlapsQuery(term, query) || CJK_STOPWORDS.contains(term)) continue;
            if (coveredDf.getOrDefault(term, 0) == df) continue;
            int restDf = restStats.containsKey(term) ? restStats.get(term)[0] : 0;
            double score = (double) df / topHosts.size() - (restHosts.isEmpty() ? 0 : (double) restDf / restHosts.size());
            if (score <= 0) continue;
            out.add(new RelatedTerm(term, df, restDf, e.getValue()[1], score));
        }
        out.sort(Comparator.comparingDouble(RelatedTerm::score).reversed()
                .thenComparing(Comparator.comparingInt(RelatedTerm::topCount).reversed())
                .thenComparing(RelatedTerm::term));
        return out.size() > limit ? List.copyOf(out.subList(0, limit)) : List.copyOf(out);
    }

    /** 至少要有幾個不同網站在前段，才推導相關詞。 */
    public static final int MIN_HOSTS = 2;

    /** host → (詞 → 該網站所有網頁的總次數)。 */
    private static Map<String, Map<String, Integer>> byHost(List<Doc> docs, Set<String> query) {
        Map<String, Map<String, Integer>> out = new HashMap<>();
        for (Doc d : docs) {
            Map<String, Integer> m = out.computeIfAbsent(d.host() == null ? "" : d.host(), h -> new HashMap<>());
            count(d.text(), query).forEach((k, v) -> m.merge(k, v, Integer::sum));
        }
        return out;
    }

    private static Map<String, int[]> stats(Map<String, Map<String, Integer>> hosts) {
        Map<String, int[]> out = new HashMap<>();
        for (Map<String, Integer> m : hosts.values()) {
            for (var e : m.entrySet()) {
                int[] s = out.computeIfAbsent(e.getKey(), k -> new int[2]);
                s[0]++;
                s[1] += e.getValue();
            }
        }
        return out;
    }

    /** 一個網頁裡出現的候選詞與次數。 */
    static Map<String, Integer> count(String text, Set<String> query) {
        Map<String, Integer> local = new HashMap<>();
        String norm = KeywordCounter.normalize(text == null ? "" : text);
        // 中文查詢詞（2 字以上）先換成空白，讓連續漢字在查詢詞處斷開：
        // 「梗圖產生器」→「 產生器」，才不會留下「圖產生器」這種被切斷的片段。
        for (String q : query) if (q.length() >= 2 && isHan(q)) norm = norm.replace(q, " ");
        String prev = null;
        Matcher w = WORD.matcher(norm);
        int prevEnd = -1;
        while (w.find()) {
            String word = w.group();
            boolean ok = !STOPWORDS.contains(word) && !word.matches(".*\\d.*");
            if (ok) {
                local.merge(word, 1, Integer::sum);
                // 拉丁語系相鄰兩字（中間只隔空白）組成片語，例如 kc green、burning room；不跨腳本拼接
                if (prev != null && isLatin(prev) && isLatin(word) && norm.substring(prevEnd, w.start()).isBlank()) {
                    local.merge(prev + " " + word, 1, Integer::sum);
                }
                prev = word;
            } else {
                prev = null;
            }
            prevEnd = w.end();
        }
        Matcher h = HAN.matcher(norm);
        while (h.find()) {
            String run = h.group();
            for (int n = 2; n <= 4; n++) {
                for (int i = 0; i + n <= run.length(); i++) {
                    String g = run.substring(i, i + n);
                    if (CJK_EDGE.indexOf(g.charAt(0)) >= 0 || CJK_EDGE.indexOf(g.charAt(n - 1)) >= 0) continue;
                    local.merge(g, 1, Integer::sum);
                }
            }
        }
        return local;
    }

    /**
     * 和查詢重複的詞不算「相關詞」。中文：互相包含就排除（單字查詢如「蛤」只排除完全相同，
     * 否則「蛤貓」這種有用的詞也會被排掉）。英文以單字為單位：查詢 cat 不會排除 category。
     */
    static boolean overlapsQuery(String term, Set<String> query) {
        for (String q : query) {
            if (term.equals(q)) return true;
            if (isHan(term)) {
                if (q.contains(term) || (q.length() >= 2 && term.contains(q))) return true;
            } else {
                List<String> words = List.of(term.split(" "));
                List<String> qWords = List.of(q.split(" "));
                if (words.contains(q) || qWords.containsAll(words)) return true;
            }
        }
        return false;
    }

    /** 一個詞的「較短組成部分」：中文為長度 ≥ 2 的真子字串，英文片語為各個單字。 */
    private static List<String> parts(String term) {
        List<String> out = new ArrayList<>();
        if (isHan(term)) {
            for (int n = 2; n < term.length(); n++)
                for (int i = 0; i + n <= term.length(); i++) out.add(term.substring(i, i + n));
        } else if (term.contains(" ")) {
            out.addAll(List.of(term.split(" ")));
        }
        return out;
    }

    private static boolean isHan(String s) {
        return !s.isEmpty() && Character.UnicodeScript.of(s.codePointAt(0)) == Character.UnicodeScript.HAN;
    }

    private static boolean isLatin(String s) {
        return !s.isEmpty() && Character.UnicodeScript.of(s.codePointAt(0)) == Character.UnicodeScript.LATIN;
    }
}
