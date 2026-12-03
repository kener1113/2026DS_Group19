package tw.edu.nccu.memedetective;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Demo 保險：把對外連線（Tavily 回應、網頁 HTML、robots.txt）存到磁碟，現場網路不穩時改用存檔重播。
 * <ul>
 *   <li>{@code demo.mode=off}（預設）：完全不讀寫存檔。</li>
 *   <li>{@code demo.mode=record}：照常連網，同時把每個回應存起來。彩排時用這個模式把 Demo 要用的查詢都跑一次。</li>
 *   <li>{@code demo.mode=replay}：不連網，只用存檔；沒有存檔的查詢會明確顯示「沒有存檔」。</li>
 * </ul>
 * 檔名是請求內容的 SHA-256，不含 API Key（Key 只放在 HTTP header，不會進入快取鍵）。
 */
@Component
public class DemoCache {
    public enum Mode { OFF, RECORD, REPLAY }

    private final Mode mode;
    private final Path dir;

    @org.springframework.beans.factory.annotation.Autowired
    public DemoCache(@Value("${demo.mode:off}") String mode, @Value("${demo.dir:demo-cache}") String dir) {
        this(Mode.valueOf(mode.strip().toUpperCase(Locale.ROOT)), Path.of(dir));
    }

    public DemoCache(Mode mode, Path dir) {
        this.mode = mode;
        this.dir = dir;
    }

    public static DemoCache off() {
        return new DemoCache(Mode.OFF, Path.of("demo-cache"));
    }

    public Mode mode() { return mode; }
    public boolean replay() { return mode == Mode.REPLAY; }
    public boolean record() { return mode == Mode.RECORD; }

    public Optional<String> get(String kind, String key) {
        Path p = file(kind, key);
        try {
            return Files.exists(p) ? Optional.of(Files.readString(p, StandardCharsets.UTF_8)) : Optional.empty();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    public synchronized void put(String kind, String key, String value) {
        try {
            Path p = file(kind, key);
            Files.createDirectories(p.getParent());
            Files.writeString(p, value, StandardCharsets.UTF_8);
            // 方便人工查看：哪個檔案對應哪個請求
            Files.writeString(dir.resolve("index.tsv"), kind + "\t" + p.getFileName() + "\t" + key.replaceAll("\\s+", " ") + "\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException("無法寫入 Demo 存檔：" + dir, e);
        }
    }

    private Path file(String kind, String key) {
        return dir.resolve(kind).resolve(sha256(key) + ".json");
    }

    static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
