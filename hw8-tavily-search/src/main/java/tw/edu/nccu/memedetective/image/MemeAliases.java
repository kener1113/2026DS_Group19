package tw.edu.nccu.memedetective.image;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tw.edu.nccu.memedetective.ranking.KeywordCounter;

/**
 * 梗名別名表：把中、英、日、韓的各種叫法對到同一個梗的英文標準名稱。
 * 例如「黑人問號」「Nick Young」「ニック・ヤング」都是 Confused Nick Young。
 *
 * <p>比對用 Trie（字首樹）：對查詢文字的每個起點沿著樹往下走，記錄走得到的最長別名，
 * 時間是 O(查詢長度 × 最長別名長度)，不管表裡有幾百個別名都不會變慢。
 * 別名表是人工整理的，不是模型產生；新增一個梗只要在 {@link #ENTRIES} 加一行。
 */
public final class MemeAliases {
    /** @param englishName 搜尋用的標準英文名稱；@param aliases 各語言的叫法（比對前會正規化：NFKC、小寫） */
    public record Entry(String englishName, List<String> aliases) {}

    /** 一次比對的結果：哪個梗、在查詢字串的哪個範圍。 */
    public record Match(Entry entry, String alias, int start, int end) {}

    static final List<Entry> ENTRIES = List.of(
            entry("Confused Nick Young", "黑人問號", "黑人問号", "問號黑人", "nick young", "confused nick young", "ニック・ヤング", "닉 영", "疑惑的黑人"),
            entry("This Is Fine", "this is fine", "著火的狗", "火場狗", "火焰狗", "狗在著火", "這樣就好", "これでいい", "이거 괜찮아", "괜찮아 개"),
            entry("Distracted Boyfriend", "distracted boyfriend", "分心男友", "劈腿男", "看別的女生", "浮気男", "바람난 남자친구"),
            entry("Woman Yelling at a Cat", "woman yelling at cat", "woman yelling at a cat", "女人對貓咆哮", "貓咪吃沙拉", "指著貓的女人", "怒れる女と猫", "소리치는 여자와 고양이"),
            entry("Drake Hotline Bling", "drake hotline bling", "drake meme", "drakeposting", "德雷克", "嘻哈歌手不要這個", "ドレイク", "드레이크"),
            entry("Doge", "doge", "柴犬梗", "神烦狗", "神煩狗", "ドージェ", "도지"),
            entry("Cheems", "cheems", "柴犬 cheems", "チームズ"),
            entry("Success Kid", "success kid", "成功小子", "握拳小孩", "成功小孩", "成功した子供", "성공한 아이"),
            entry("Daily Struggle Two Buttons", "two buttons", "兩個按鈕", "两个按钮", "二選一按鈕", "冒汗按按鈕", "2つのボタン", "두 개의 버튼"),
            entry("Panda Face", "panda face", "熊貓人臉", "熊猫头", "熊貓頭", "熊猫头表情包"),
            entry("Huh Cat", "huh cat", "蛤貓", "白貓蛤", "貓咪蛤", "蛤？貓", "はぁ猫", "허 고양이"),
            entry("Surprised Pikachu", "surprised pikachu", "驚訝皮卡丘", "震驚皮卡丘", "驚いたピカチュウ", "놀란 피카츄"),
            entry("Grumpy Cat", "grumpy cat", "不爽貓", "臭臉貓", "生氣貓", "不機嫌な猫", "심술궂은 고양이"),
            entry("Expanding Brain", "expanding brain", "galaxy brain", "大腦進化", "腦袋進化", "脳が拡大"),
            entry("Change My Mind", "change my mind", "改變我的想法", "改变我的想法", "考えを変えて"),
            entry("Roll Safe", "roll safe", "聰明黑人", "指著頭的黑人", "ロールセーフ", "롤 세이프"),
            entry("Gigachad", "gigachad", "giga chad", "吉加查德", "ギガチャド", "기가차드"),
            entry("Pepe the Frog", "pepe", "佩佩蛙", "悲傷蛙", "sad frog", "ペペ", "페페"),
            entry("Trollface", "trollface", "troll face", "酸民臉", "賤笑臉", "トロールフェイス", "트롤페이스"),
            entry("Stonks", "stonks", "股票上漲", "ストンクス"),
            entry("Disaster Girl", "disaster girl", "災難女孩", "災難小女孩", "放火女孩", "災害ガール"),
            entry("Hide the Pain Harold", "hide the pain harold", "痛苦老爺爺", "哈洛德", "ハロルド"),
            entry("Bad Luck Brian", "bad luck brian", "倒楣布萊恩", "衰神布萊恩"),
            entry("Mocking SpongeBob", "mocking spongebob", "spongebob mocking", "嘲諷海綿寶寶", "雞肉海綿寶寶", "からかうスポンジボブ"),
            entry("Wojak", "wojak", "沃賈克", "ウォジャック"),
            entry("Rickroll", "rickroll", "rick roll", "被騙點開", "リックロール"));

    /** 句子裡出現這些字，表示使用者已經說了「梗圖」，不必再補。 */
    private static final List<String> MEME_WORDS = List.of("meme", "memes", "梗圖", "梗图", "迷因", "表情包", "ミーム", "밈", "мем", "template");

    private static final Trie TRIE = new Trie();

    static {
        for (Entry e : ENTRIES) {
            TRIE.insert(KeywordCounter.normalize(e.englishName()), e);
            for (String a : e.aliases()) TRIE.insert(KeywordCounter.normalize(a), e);
        }
    }

    private MemeAliases() {}

    private static Entry entry(String englishName, String... aliases) {
        return new Entry(englishName, List.of(aliases));
    }

    public static int size() { return ENTRIES.size(); }

    /** 找出查詢裡所有別名（最長優先、不重疊，依出現位置排列）。 */
    public static List<Match> find(String query) {
        return TRIE.findAll(KeywordCounter.normalize(query == null ? "" : query));
    }

    public static boolean mentionsMeme(String query) {
        String n = KeywordCounter.normalize(query == null ? "" : query);
        for (String w : MEME_WORDS) if (KeywordCounter.countNormalized(n, w) > 0) return true;
        return false;
    }

    /** 字首樹：節點以 Unicode code point 為邊，英文與中日韓都能用同一棵樹。 */
    static final class Trie {
        private static final class Node {
            final Map<Integer, Node> next = new HashMap<>();
            Entry entry;
            String alias;
        }

        private final Node root = new Node();

        void insert(String alias, Entry entry) {
            if (alias.isEmpty()) return;
            Node n = root;
            for (int i = 0; i < alias.length(); ) {
                int cp = alias.codePointAt(i);
                n = n.next.computeIfAbsent(cp, k -> new Node());
                i += Character.charCount(cp);
            }
            n.entry = entry;
            n.alias = alias;
        }

        List<Match> findAll(String text) {
            List<Match> out = new ArrayList<>();
            int i = 0;
            while (i < text.length()) {
                Node n = root;
                Match best = null;
                int j = i;
                while (j < text.length()) {
                    int cp = text.codePointAt(j);
                    n = n.next.get(cp);
                    if (n == null) break;
                    j += Character.charCount(cp);
                    if (n.entry != null && boundaryOk(text, i, j)) best = new Match(n.entry, n.alias, i, j);
                }
                if (best != null) {
                    out.add(best);
                    i = best.end();
                } else {
                    i += Character.charCount(text.codePointAt(i));
                }
            }
            return out;
        }

        /** 英文別名要以單字為單位（pepe 不該命中 pepperoni），中日韓不需要。 */
        private static boolean boundaryOk(String text, int start, int end) {
            if (isAsciiAlnum(text.codePointAt(start)) && start > 0 && Character.isLetterOrDigit(text.codePointBefore(start))) return false;
            if (isAsciiAlnum(text.codePointBefore(end)) && end < text.length() && Character.isLetterOrDigit(text.codePointAt(end))) return false;
            return true;
        }

        private static boolean isAsciiAlnum(int cp) {
            return cp < 128 && Character.isLetterOrDigit(cp);
        }
    }
}
