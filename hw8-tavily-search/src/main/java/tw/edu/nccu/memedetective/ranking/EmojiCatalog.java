package tw.edu.nccu.memedetective.ranking;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Emoji 表情符號語意檢索與轉譯目錄（零外部相依、O(n) Unicode 碼點掃描）。
 *
 * <p>解決 Tavily 搜尋引擎對純 Emoji 查詢回傳 HTTP 400/422、以及網頁內文與圖片描述大多以中／英文詞彙而非原始符號記載的問題：
 * <ul>
 *   <li>內建超過 120 個高頻梗圖、情緒、動物與日常 Emoji 的中／英與迷因別名對照（自動忽略變體選擇器 FE0F 與膚色修飾符）。</li>
 *   <li>對未收錄之冷門 Unicode Emoji，自動透過 Java 內建 {@link Character#getName(int)} 推導乾淨的英文語意詞。</li>
 *   <li>依查詢語境自動選擇繁中或英文轉譯，並去重連續重複符號（如 {@code 😂😂😂} → {@code laughing crying}）。</li>
 * </ul>
 */
public final class EmojiCatalog {
    public record EmojiEntry(String en, String zh, List<String> aliases) {}

    private static final Set<String> UNICODE_NAME_NOISE = Set.of(
            "FACE", "WITH", "OF", "AND", "THE", "IN", "ON", "AT", "TO", "FOR", "A", "AN",
            "EMOJI", "SYMBOL", "SIGN", "MARK", "BUTTON", "CIRCLED", "SQUARED", "NEGATIVE",
            "LATIN", "CAPITAL", "SMALL", "LETTER", "HEAVY", "MEDIUM", "LARGE", "UPWARDS", "DOWNWARDS");

    private static final Map<String, EmojiEntry> CATALOG = new LinkedHashMap<>();

    static {
        // 情緒與經典梗圖表情
        add("😂", "laughing crying", "笑哭", "laughing", "crying", "笑死", "lol");
        add("🤣", "rolling laughing", "笑翻", "rofl", "laughing", "笑死");
        add("😭", "crying", "哭", "sobbing", "sad", "大哭");
        add("😢", "crying sad", "難過", "tear", "哭");
        add("🥺", "pleading eyes", "委屈", "pleading", "sad", "拜託");
        add("😡", "angry", "生氣", "mad", "rage", "怒");
        add("😤", "angry huff", "氣噗噗", "frustrated", "angry");
        add("🤬", "swearing angry", "暴怒", "cursing", "angry", "髒話");
        add("😱", "screaming shocked", "驚恐", "shocked", "scream");
        add("🤯", "mind blown", "震撼", "exploding head", "shocked", "震驚");
        add("🤔", "thinking", "思考", "hmm", "confused", "蛤");
        add("😏", "smirk", "奸笑", "smirking", "得意");
        add("😎", "cool sunglasses", "墨鏡", "cool", "deal with it");
        add("🙄", "eye roll", "白眼", "rolling eyes", "無言");
        add("😬", "grimacing awkward", "尷尬", "awkward", "yikes");
        add("🫠", "melting", "融化", "awkward", "尷尬");
        add("🫡", "salute", "敬禮", "respect", "saluting");
        add("🤡", "clown", "小丑", "clown world", "搞笑");
        add("💀", "skull", "骷髏", "dead", "laughing", "笑死");
        add("☠", "skull crossbones", "骷髏", "dead", "skull");
        add("🗿", "moai", "摩艾", "stone face", "bruh", "無言");
        add("👀", "eyes looking", "偷看", "eyes", "side eye", "吃瓜");
        add("😳", "flushed shocked", "臉紅", "embarrassed", "shocked");
        add("🥵", "hot sweating", "熱", "sweating");
        add("🥶", "freezing cold", "冷", "frozen");
        add("🤮", "vomiting", "吐", "disgusted", "噁心");
        add("🤢", "nauseated", "噁心", "sick", "disgusted");
        add("🥴", "woozy drunk", "暈", "dizzy", "drunk");
        add("😴", "sleeping", "睡覺", "tired", "sleepy", "想睡");
        add("😈", "devil smiling", "惡魔", "evil", "壞笑");
        add("😇", "angel innocent", "天使", "innocent");
        add("🥳", "party celebration", "慶祝", "party");
        add("🤩", "star struck amazed", "崇拜", "excited");
        add("😍", "heart eyes love", "愛心眼", "love");
        add("🥰", "smiling hearts love", "幸福", "love");
        add("😘", "blowing kiss", "飛吻", "kiss");
        add("😜", "winking tongue", "吐舌", "silly");
        add("🤪", "zany crazy", "發瘋", "crazy", "goofy");
        add("🤨", "raised eyebrow", "懷疑", "sus", "rock eyebrow");
        add("🧐", "monocle inspecting", "觀察", "detective", "偵探");
        add("😕", "confused", "困惑", "huh", "蛤");
        add("😒", "unamused", "無奈", "annoyed", "傻眼");
        add("😔", "pensive sad", "失落", "sad");
        add("😞", "disappointed", "失望", "sad");
        add("😩", "weary tired", "崩潰", "exhausted", "累");
        add("😫", "tired exhausted", "崩潰", "stressed", "累");
        add("🥱", "yawning bored", "打哈欠", "bored", "sleepy");
        add("😮", "surprised mouth open", "驚訝", "surprised", "pikachu");
        add("😲", "astonished shocked", "震驚", "shocked");
        add("😵", "dizzy knocked out", "暈倒", "dizzy");
        add("🤐", "zipper mouth", "閉嘴", "quiet");
        add("🤫", "shushing quiet", "噓", "secret");
        add("🤭", "giggling hand over mouth", "偷笑", "oops");
        add("😶", "speechless", "無語", "blank", "沉默");
        add("😐", "neutral poker face", "面無表情", "poker face", "無言");
        add("😑", "expressionless", "無言", "deadpan", "傻眼");
        add("🙃", "upside down smile", "微笑", "sarcastic", "無奈");
        add("🙂", "slightly smiling", "微笑", "this is fine", "尷尬笑");
        add("😀", "grinning happy", "開心", "happy", "smile");
        add("😁", "beaming grin", "大笑", "happy");
        add("😆", "laughing squinting", "大笑", "laughing", "haha");
        add("😅", "sweat smile", "苦笑", "awkward", "nervous");
        add("😊", "smiling blush", "微笑", "happy");
        add("🥲", "smiling tear", "笑中帶淚", "pain", "苦笑");
        add("😌", "relieved peaceful", "安心", "calm");

        // 手勢、人物與符號
        add("👍", "thumbs up", "讚", "good", "ok", "approved");
        add("👎", "thumbs down", "倒讚", "bad", "boo");
        add("👏", "clapping", "拍手", "applause");
        add("🙏", "praying please", "拜託", "thank you", "please", "感謝");
        add("🤝", "handshake", "握手", "deal", "agreement");
        add("👌", "ok hand", "OK", "perfect", "nice");
        add("✌", "peace victory", "勝利", "peace");
        add("🤞", "crossed fingers luck", "祈禱", "luck");
        add("💪", "flexing strong", "強壯", "muscle", "加油");
        add("🫶", "heart hands", "比心", "love");
        add("❤", "heart love", "愛心", "love", "heart");
        add("💔", "broken heart", "心碎", "heartbreak", "sad");
        add("🔥", "fire", "火", "lit", "burning", "著火");
        add("💯", "100 percent", "滿分", "perfect", "hundred");
        add("✨", "sparkles", "閃亮", "magic", "sparkle");
        add("⚡", "lightning", "閃電", "electric", "fast");
        add("💥", "explosion boom", "爆炸", "boom");
        add("💢", "anger symbol", "生氣", "angry");
        add("💦", "sweat drops", "流汗", "sweat");
        add("💨", "running away fast", "逃跑", "dash");
        add("🤷", "shrug", "攤手", "idk", "whatever");
        add("🤦", "facepalm", "扶額", "disappointed", "無言");
        add("🏃", "running", "奔跑", "run", "escape");
        add("👨‍👩‍👧", "family", "家庭", "parents");
        add("👨‍👩‍👧‍👦", "family", "家庭", "parents");
        add("👻", "ghost", "鬼", "spooky");
        add("👽", "alien", "外星人", "ufo");
        add("🤖", "robot", "機器人", "ai", "bot");
        add("💩", "poop", "大便", "shit");
        add("🧠", "brain", "大腦", "smart", "big brain", "galaxy brain");

        // 動物（梗圖最常出現）
        add("🐱", "cat", "貓", "kitten", "白貓", "貓咪");
        add("🐈", "cat", "貓", "kitten", "貓咪");
        add("😸", "grinning cat", "笑貓", "cat", "貓");
        add("😹", "laughing cat", "笑哭貓", "cat", "laughing", "貓");
        add("😿", "crying cat", "哭貓", "cat", "crying", "sad cat", "貓");
        add("🙀", "shocked cat", "驚訝貓", "cat", "shocked", "貓");
        add("🐶", "dog", "狗", "doge", "puppy", "柴犬");
        add("🐕", "dog", "狗", "doge", "shiba");
        add("🐸", "frog", "青蛙", "pepe", "kermit");
        add("🦆", "duck", "鴨子", "goose");
        add("🐒", "monkey", "猴子", "ape");
        add("🐵", "monkey", "猴子", "monkey puppet");
        add("🦍", "gorilla", "大猩猩", "harambe", "ape");
        add("🐼", "panda", "熊貓", "熊貓頭");
        add("🐻", "bear", "熊", "polar bear");
        add("🦊", "fox", "狐狸");
        add("🐰", "rabbit", "兔子", "bunny");
        add("🐹", "hamster", "倉鼠", "scared hamster");
        add("🐭", "mouse", "老鼠", "rat");
        add("🐮", "cow", "牛");
        add("🐷", "pig", "豬");
        add("🐔", "chicken", "雞");
        add("🐧", "penguin", "企鵝");
        add("🐦", "bird", "鳥");
        add("🦉", "owl", "貓頭鷹");
        add("🦈", "shark", "鯊魚");
        add("🐳", "whale", "鯨魚");
        add("🐙", "octopus", "章魚");
        add("🐍", "snake", "蛇");
        add("🦖", "dinosaur", "恐龍", "t-rex");
        add("🦕", "dinosaur", "恐龍");
        add("🦄", "unicorn", "獨角獸");
        add("🐴", "horse", "馬", "juan");
        add("🐢", "turtle", "烏龜");
        add("🦀", "crab", "螃蟹", "crab rave");

        // 物件、飲食與迷因常客
        add("🌈", "rainbow", "彩虹", "七彩", "colorful");
        add("☕", "coffee", "咖啡", "tea", "kermit");
        add("🍺", "beer", "啤酒", "cheers");
        add("🍕", "pizza", "披薩");
        add("🍔", "burger", "漢堡");
        add("🍜", "ramen noodles", "拉麵");
        add("🍌", "banana", "香蕉");
        add("📈", "stonks chart up", "暴漲", "stocks", "stonks");
        add("📉", "chart down crash", "暴跌", "stocks", "not stonks");
        add("💰", "money", "錢", "rich", "cash");
        add("💸", "money flying", "花錢", "broke", "money");
        add("🎉", "party celebration", "慶祝", "confetti");
        add("🚀", "rocket", "火箭", "to the moon");
        add("💻", "laptop computer", "電腦", "coding", "work");
        add("📱", "phone smartphone", "手機");
        add("🎮", "gaming video game", "遊戲", "gamer");
        add("🎤", "microphone singing", "麥克風", "唱歌");
        add("🎵", "music", "音樂");
        add("🎶", "music", "音樂");
        add("⏰", "alarm clock morning", "鬧鐘", "late", "早安");
        add("🚨", "siren alert", "警報", "police", "warning");
        add("👑", "crown king", "皇冠", "king", "queen");
        add("🏆", "trophy winner", "獎盃", "win");
        add("💣", "bomb", "炸彈");
        add("🌟", "star", "星星");
        add("⭐", "star", "星星");
        add("🌙", "moon", "月亮", "night");
        add("☀", "sun", "太陽");
        add("🌧", "rain", "下雨");
        add("❄", "snow", "下雪", "cold");
        add("🌸", "cherry blossom", "櫻花");
        add("🌹", "rose", "玫瑰");
        add("❓", "question huh", "問號", "confused", "蛤");
        add("❗", "exclamation", "驚嘆號", "alert");
    }

    private EmojiCatalog() {}

    private static void add(String emoji, String en, String zh, String... aliases) {
        CATALOG.put(canonicalKey(emoji), new EmojiEntry(en, zh, List.of(aliases)));
    }

    /** 判斷單一 Unicode 碼點是否屬於 Emoji 繪文字（排除一般拉丁／CJK 文字、標點與獨立膚色修飾符）。 */
    public static boolean isEmojiCodePoint(int cp) {
        if (isSkinTone(cp)) return false;
        return (cp >= 0x1F300 && cp <= 0x1FAFF)
                || (cp >= 0x2600 && cp <= 0x27BF)
                || (cp >= 0x1F1E6 && cp <= 0x1F1FF)
                || (cp >= 0x1F170 && cp <= 0x1F251)
                || cp == 0x1F004 || cp == 0x1F0CF
                || (cp >= 0x231A && cp <= 0x231B)
                || (cp >= 0x23E9 && cp <= 0x23FA)
                || cp == 0x203C || cp == 0x2049
                || cp == 0x2B50 || cp == 0x2B55
                || cp == 0x2934 || cp == 0x2935
                || cp == 0x3030 || cp == 0x303D
                || cp == 0x3297 || cp == 0x3299;
    }

    private static boolean isSkinTone(int cp) {
        return cp >= 0x1F3FB && cp <= 0x1F3FF;
    }

    private static boolean isRegionalIndicator(int cp) {
        return cp >= 0x1F1E6 && cp <= 0x1F1FF;
    }

    public static boolean hasEmoji(String text) {
        if (text == null || text.isEmpty()) return false;
        for (int i = 0; i < text.length(); ) {
            int cp = text.codePointAt(i);
            if (isEmojiCodePoint(cp)) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    /** 去除變體選擇器（FE0F/FE0E）與膚色修飾符，取得統一查表鍵。 */
    public static String canonicalKey(String emojiCluster) {
        if (emojiCluster == null || emojiCluster.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(emojiCluster.length());
        for (int i = 0; i < emojiCluster.length(); ) {
            int cp = emojiCluster.codePointAt(i);
            if (cp != 0xFE0F && cp != 0xFE0E && !isSkinTone(cp)) {
                sb.appendCodePoint(cp);
            }
            i += Character.charCount(cp);
        }
        return sb.toString();
    }

    /**
     * 將輸入拆成文字與獨立 Emoji 群組（例如 {@code "白貓😭🔥"} → {@code ["白貓", "😭", "🔥"]}、
     * {@code "👨‍👩‍👧‍👦"} 完整保留為單一群組）。
     */
    public static List<String> tokenizePreservingEmoji(String text) {
        if (text == null || text.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        StringBuilder wordBuf = new StringBuilder();
        int len = text.length();
        for (int i = 0; i < len; ) {
            int cp = text.codePointAt(i);
            int step = Character.charCount(cp);
            if (Character.isWhitespace(cp)) {
                flushWord(wordBuf, out);
                i += step;
                continue;
            }
            if (isEmojiCodePoint(cp)) {
                flushWord(wordBuf, out);
                StringBuilder cluster = new StringBuilder();
                cluster.appendCodePoint(cp);
                int j = i + step;
                // 國旗兩碼配對（Regional Indicator pair）
                if (isRegionalIndicator(cp) && j < len) {
                    int nextCp = text.codePointAt(j);
                    if (isRegionalIndicator(nextCp)) {
                        cluster.appendCodePoint(nextCp);
                        j += Character.charCount(nextCp);
                    }
                }
                while (j < len) {
                    int nextCp = text.codePointAt(j);
                    int nextStep = Character.charCount(nextCp);
                    if (nextCp == 0xFE0F || nextCp == 0xFE0E || nextCp == 0x20E3 || isSkinTone(nextCp)) {
                        cluster.appendCodePoint(nextCp);
                        j += nextStep;
                    } else if (nextCp == 0x200D && j + nextStep < len) {
                        int joinedCp = text.codePointAt(j + nextStep);
                        if (!isEmojiCodePoint(joinedCp)) break;
                        // ZWJ 串接下一個 Emoji 碼點（如 👨‍👩‍👧‍👦、🤦‍♂️、❤️‍🔥）
                        cluster.appendCodePoint(nextCp);
                        j += nextStep;
                        cluster.appendCodePoint(joinedCp);
                        j += Character.charCount(joinedCp);
                    } else {
                        break;
                    }
                }
                out.add(cluster.toString());
                i = j;
            } else {
                // 孤立的變體選擇器／ZWJ／鍵帽組合符／膚色修飾符不混入一般文字詞
                if (cp != 0xFE0F && cp != 0xFE0E && cp != 0x200D && cp != 0x20E3 && !isSkinTone(cp)) {
                    wordBuf.appendCodePoint(cp);
                }
                i += step;
            }
        }
        flushWord(wordBuf, out);
        return out;
    }

    private static void flushWord(StringBuilder buf, List<String> out) {
        if (!buf.isEmpty()) {
            String s = buf.toString().strip();
            if (!s.isEmpty()) out.add(s);
            buf.setLength(0);
        }
    }

    /** 查詢 Emoji 語意條目：優先命中內建梗圖字典，其次解析國旗代碼，否則自動以 Unicode 官方名稱推導英文關鍵字。 */
    public static Optional<EmojiEntry> lookup(String emojiCluster) {
        if (emojiCluster == null || !hasEmoji(emojiCluster)) return Optional.empty();
        String key = canonicalKey(emojiCluster);
        if (key.isEmpty()) return Optional.empty();
        EmojiEntry exact = CATALOG.get(key);
        if (exact != null) return Optional.of(exact);
        // 兩碼國旗 Regional Indicator（例如 🇹🇼 -> taiwan / 台灣、🇯🇵 -> japan / 日本）
        Optional<EmojiEntry> flag = deriveFlagCountry(key);
        if (flag.isPresent()) return flag;
        // 若是 ZWJ 複合表情（如 🤦‍♂️、🤷‍♀️），嘗試用第一個主 Emoji 碼點比對
        int firstCp = key.codePointAt(0);
        EmojiEntry byFirst = CATALOG.get(new String(Character.toChars(firstCp)));
        if (byFirst != null) return Optional.of(byFirst);
        String derived = deriveFromUnicodeName(firstCp);
        if (derived.isEmpty()) return Optional.empty();
        return Optional.of(new EmojiEntry(derived, "", List.of()));
    }

    private static Optional<EmojiEntry> deriveFlagCountry(String key) {
        int cp1 = key.codePointAt(0);
        int step1 = Character.charCount(cp1);
        if (!isRegionalIndicator(cp1) || step1 >= key.length()) return Optional.empty();
        int cp2 = key.codePointAt(step1);
        if (!isRegionalIndicator(cp2) || step1 + Character.charCount(cp2) != key.length()) return Optional.empty();
        String iso = "" + (char) ('A' + (cp1 - 0x1F1E6)) + (char) ('A' + (cp2 - 0x1F1E6));
        Locale region = new Locale.Builder().setRegion(iso).build();
        String en = region.getDisplayCountry(Locale.ENGLISH).toLowerCase(Locale.ROOT).strip();
        if (en.isEmpty() || en.equalsIgnoreCase(iso)) return Optional.empty();
        String zh = region.getDisplayCountry(Locale.TRADITIONAL_CHINESE).strip();
        if (zh.equalsIgnoreCase(iso)) zh = "";
        return Optional.of(new EmojiEntry(en, zh, List.of(iso.toLowerCase(Locale.ROOT))));
    }

    private static String deriveFromUnicodeName(int cp) {
        String name = Character.getName(cp);
        if (name == null || name.isBlank()) return "";
        List<String> kept = new ArrayList<>();
        List<String> all = new ArrayList<>();
        for (String raw : name.split("[\\s-]+")) {
            if (raw.isEmpty()) continue;
            all.add(raw.toLowerCase(Locale.ROOT));
            if (!UNICODE_NAME_NOISE.contains(raw)) kept.add(raw.toLowerCase(Locale.ROOT));
        }
        List<String> src = kept.isEmpty() ? all : kept;
        return String.join(" ", src.stream().limit(3).toList());
    }

    /** 取得單一 Emoji 的所有中英與別名變體（供 ImageRanker 概念擴充打分）。 */
    public static List<String> variantsFor(String emojiCluster) {
        Optional<EmojiEntry> opt = lookup(emojiCluster);
        if (opt.isEmpty()) return List.of();
        EmojiEntry e = opt.get();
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

    /**
     * 將含 Emoji 的查詢轉成搜尋引擎（Tavily）可理解的語意查詢字串；不含 Emoji 時原樣回傳。
     * <p>例如：{@code "🐱😭"} → {@code "cat crying"}、{@code "😂😂😂"} → {@code "laughing crying"}、
     * {@code "白貓 😭"} → {@code "白貓 哭"}。
     */
    public static String toSearchQuery(String query) {
        if (query == null || !hasEmoji(query)) return query == null ? "" : query;
        boolean preferZh = SitePolicy.HAS_HAN.matcher(query).find() && !SitePolicy.HAS_KANA.matcher(query).find();
        List<String> tokens = tokenizePreservingEmoji(query);
        Set<String> seen = new LinkedHashSet<>();
        List<String> out = new ArrayList<>();
        for (String tok : tokens) {
            if (hasEmoji(tok)) {
                Optional<EmojiEntry> opt = lookup(tok);
                if (opt.isEmpty()) continue;
                EmojiEntry e = opt.get();
                String mapped = (preferZh && !e.zh().isBlank()) ? e.zh() : e.en();
                if (mapped.isBlank()) mapped = e.en();
                for (String part : mapped.split("\\s+")) {
                    String norm = part.toLowerCase(Locale.ROOT);
                    if (!part.isBlank() && seen.add(norm)) out.add(part);
                }
            } else {
                String norm = tok.toLowerCase(Locale.ROOT);
                if (seen.add(norm)) out.add(tok);
            }
        }
        String joined = String.join(" ", out).strip();
        if (joined.isEmpty()) return query;
        if (joined.codePointCount(0, joined.length()) > 300) {
            joined = joined.substring(0, joined.offsetByCodePoints(0, 300));
        }
        return joined;
    }

    /** 供 /pages 與 /sites 自動拆詞使用：把 Emoji 轉成可直接對真實網頁計分的語意關鍵字。 */
    public static List<String> semanticKeywordsFor(String emojiCluster, boolean preferZh) {
        Optional<EmojiEntry> opt = lookup(emojiCluster);
        if (opt.isEmpty()) return List.of(emojiCluster);
        EmojiEntry e = opt.get();
        String chosen = (preferZh && !e.zh().isBlank()) ? e.zh() : e.en();
        if (chosen.isBlank()) return List.of(emojiCluster);
        List<String> out = new ArrayList<>();
        for (String part : chosen.split("\\s+")) {
            if (!part.isBlank()) out.add(part);
        }
        return out.isEmpty() ? List.of(emojiCluster) : out;
    }
}
