package tw.edu.nccu.memedetective;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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

/**
 * 手動置頂圖片：把圖片放進本機 pinned/ 資料夾，檔名（不含副檔名）等於查詢字串時，
 * 在 /images 結果最前面顯示，並標示「手動置頂」。不參與 FinalScore 計分與排名。
 * 同一個查詢要放多張時，檔名寫成「查詢_1.png」「查詢_2.png」。
 * pinned/ 已列入 .gitignore，圖片只存在本機，不會上傳到 GitHub。
 */
@Controller
public class PinnedImages {
    private static final Map<String, MediaType> TYPES = Map.of(
            "png", MediaType.IMAGE_PNG, "jpg", MediaType.IMAGE_JPEG, "jpeg", MediaType.IMAGE_JPEG,
            "gif", MediaType.IMAGE_GIF, "webp", MediaType.parseMediaType("image/webp"));
    private final Path dir;

    public PinnedImages(@Value("${pinned.dir:pinned}") String dir) {
        this.dir = Path.of(dir).toAbsolutePath().normalize();
    }

    /** 回傳這個查詢的置頂圖片檔名（依檔名排序）；資料夾不存在或沒有符合的檔案時回傳空清單。 */
    public List<String> find(String query) {
        String key = normalize(query);
        if (key.isEmpty() || !Files.isDirectory(dir)) return List.of();
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(p -> p.getFileName().toString())
                    .filter(name -> TYPES.containsKey(extension(name)))
                    .filter(name -> {
                        String stem = normalize(name.substring(0, name.lastIndexOf('.')));
                        return stem.equals(key) || stem.matches(java.util.regex.Pattern.quote(key) + "_\\d+");
                    })
                    .sorted()
                    .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /** 只回傳 pinned/ 資料夾裡實際存在的圖片，檔名含路徑字元（../）一律 404。 */
    @GetMapping("/pinned/{name}")
    public ResponseEntity<Resource> serve(@PathVariable String name) {
        MediaType type = TYPES.get(extension(name));
        Path file = dir.resolve(name).normalize();
        if (type == null || !file.getParent().equals(dir) || !Files.isRegularFile(file)) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(type).body(new FileSystemResource(file));
    }

    private static String normalize(String s) {
        return s == null ? "" : s.strip().replaceAll("\\s+", "").toLowerCase(Locale.ROOT);
    }

    private static String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
