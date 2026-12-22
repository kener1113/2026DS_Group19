package tw.edu.nccu.memedetective;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tw.edu.nccu.memedetective.image.ImageCandidate;

/**
 * 本機梗圖庫（混合檢索的第二個召回來源）：網路上找不到的梗圖，放進本機 local-memes/ 資料夾，
 * 旁邊放同名 .txt 寫圖片描述（例如「郁方.png」＋「郁方.txt」）。
 * 查詢的每個詞都出現在檔名或描述中時成為候選，再與 Tavily 候選以 RRF 融合，用同一套 FinalScore 重排；
 * 描述記為 V（圖片描述），檔名照常算進 K，沒有來源網頁的欄位記為 Missing。
 * 另可放 local-memes/related.txt：每行一組相關詞（以逗號或頓號分隔，例如「郁方, 郁小方, 豪門媳婦郁方」），
 * 同一行的詞彼此互為別名（查任一個都找得到這組圖片）與相關搜尋（顯示在結果下方的相關搜尋列最前面）。
 * local-memes/ 已列入 .gitignore，圖片、描述與相關詞都只存在本機，不會上傳到 GitHub。
 */
@Controller
public class LocalMemeLibrary {
    static final int MAX_CANDIDATES = 10;
    private static final Map<String, MediaType> TYPES = Map.of(
            "png", MediaType.IMAGE_PNG, "jpg", MediaType.IMAGE_JPEG, "jpeg", MediaType.IMAGE_JPEG,
            "gif", MediaType.IMAGE_GIF, "webp", MediaType.parseMediaType("image/webp"));
    private final Path dir;

    public LocalMemeLibrary(@Value("${local-memes.dir:local-memes}") String dir) {
        this.dir = Path.of(dir).toAbsolutePath().normalize();
        RelatedTerms.curated = this::relatedFor;
    }

    /** 讀取 related.txt 的相關詞組；檔案不存在或讀取失敗時回傳空清單。每次查詢重新讀檔，改完不用重開網站。 */
    List<List<String>> groups() {
        Path file = dir.resolve("related.txt");
        if (!Files.isRegularFile(file)) return List.of();
        try {
            List<List<String>> out = new ArrayList<>();
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                String l = line.strip();
                if (l.isEmpty() || l.startsWith("#")) continue;
                List<String> words = Arrays.stream(l.split("[,，、]")).map(String::strip).filter(w -> !w.isEmpty()).distinct().toList();
                if (words.size() >= 2) out.add(words);
            }
            return out;
        } catch (IOException e) {
            return List.of();
        }
    }

    /** 查詢含有某組的任一個詞時，回傳同組的其他詞（依檔案順序），當成相關搜尋。 */
    public List<String> relatedFor(String query) {
        String q = normalize(query);
        if (q.isEmpty()) return List.of();
        List<String> out = new ArrayList<>();
        for (List<String> g : groups()) {
            if (g.stream().noneMatch(w -> q.contains(normalize(w)))) continue;
            for (String w : g) if (!q.equals(normalize(w)) && !out.contains(w)) out.add(w);
        }
        return out;
    }

    /** 同組別名：查詢詞屬於某組時，該組任一個詞出現在檔名或描述中都算命中。 */
    private List<String> aliasesOf(String token, List<List<String>> groups) {
        List<String> out = new ArrayList<>(List.of(token));
        for (List<String> g : groups) {
            if (g.stream().anyMatch(w -> normalize(w).equals(token))) g.forEach(w -> out.add(normalize(w)));
        }
        return out;
    }

    /** 回傳符合查詢的本機候選（依檔名排序，最多 10 張）；資料夾不存在時回傳空清單。 */
    public List<ImageCandidate> search(String query) {
        List<String> tokens = Arrays.stream(normalize(query).split(" ")).filter(t -> !t.isEmpty()).toList();
        if (tokens.isEmpty() || !Files.isDirectory(dir)) return List.of();
        List<List<String>> groups = groups();
        List<ImageCandidate> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path p : files.sorted().toList()) {
                String name = p.getFileName().toString();
                if (!TYPES.containsKey(extension(name))) continue;
                String description = description(p);
                String haystack = normalize(stem(name) + " " + description);
                if (!tokens.stream().allMatch(t -> aliasesOf(t, groups).stream().anyMatch(haystack::contains))) continue;
                // 描述含某組相關詞時，把同組別名附在描述後面，讓查「郁小方」時 V（圖片描述）也能命中
                List<String> aliases = new ArrayList<>();
                for (List<String> g : groups) {
                    if (g.stream().anyMatch(w -> haystack.contains(normalize(w)))) {
                        for (String w : g) if (!haystack.contains(normalize(w)) && !aliases.contains(w)) aliases.add(w);
                    }
                }
                String shown = aliases.isEmpty() ? description : (description + " 別名 " + String.join(" ", aliases)).strip();
                out.add(new ImageCandidate(urlFor(name), "", "", shown, out.size() + 1, 0, query,
                        ImageCandidate.Origin.LOCAL_LIBRARY, "本機梗圖庫"));
                if (out.size() == MAX_CANDIDATES) break;
            }
        } catch (IOException e) {
            return List.of();
        }
        return out;
    }

    /**
     * 封鎖清單：local-memes/blocked.txt 每行一段網址片段（# 開頭為註解），圖片網址含有任一片段就從結果移除。
     * 用來拿掉不適合出現的圖片（例如內容涉及暴力、憂鬱症、霸凌）；剩下的候選重新編號 1..n，等同 Tavily 沒有回傳那張圖。
     * 每次搜尋重新讀檔，改完存檔即可生效。
     */
    public List<ImageCandidate> withoutBlocked(List<ImageCandidate> candidates) {
        List<String> blocked = blockedFragments();
        if (blocked.isEmpty()) return candidates;
        List<ImageCandidate> out = new ArrayList<>();
        for (ImageCandidate c : candidates) {
            String url = c.imageUrl() == null ? "" : c.imageUrl().toLowerCase(Locale.ROOT);
            if (blocked.stream().anyMatch(url::contains)) continue;
            out.add(new ImageCandidate(c.imageUrl(), c.sourcePageUrl(), c.sourceTitle(), c.apiDescription(),
                    out.size() + 1, c.resultRank(), c.queryId(), c.origin(), c.sourceEvidence()));
        }
        return out.size() == candidates.size() ? candidates : out;
    }

    private List<String> blockedFragments() {
        Path file = dir.resolve("blocked.txt");
        if (!Files.isRegularFile(file)) return List.of();
        try {
            return Files.readAllLines(file, StandardCharsets.UTF_8).stream().map(String::strip)
                    .filter(l -> !l.isEmpty() && !l.startsWith("#")).map(l -> l.toLowerCase(Locale.ROOT)).toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** 只回傳 local-memes/ 資料夾裡實際存在的圖片，檔名含路徑字元（../）一律 404。 */
    @GetMapping("/local-memes/{name}")
    public ResponseEntity<Resource> serve(@PathVariable String name) {
        MediaType type = TYPES.get(extension(name));
        Path file = dir.resolve(name).normalize();
        if (type == null || !file.getParent().equals(dir) || !Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(type).body(new FileSystemResource(file));
    }

    static String urlFor(String fileName) {
        return "/local-memes/" + URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String description(Path image) {
        Path txt = image.resolveSibling(stem(image.getFileName().toString()) + ".txt");
        try {
            return Files.isRegularFile(txt) ? Files.readString(txt, StandardCharsets.UTF_8).strip() : "";
        } catch (IOException e) {
            return "";
        }
    }

    private static String normalize(String s) {
        return s == null ? "" : s.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private static String stem(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
