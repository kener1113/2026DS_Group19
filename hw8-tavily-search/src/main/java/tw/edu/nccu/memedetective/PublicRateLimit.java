package tw.edu.nccu.memedetective;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * 公開部署用的搜尋次數上限：網站放上雲端後，任何人都能搜尋，每次搜尋都會用掉 Tavily 額度。
 * <ul>
 *   <li>{@code ratelimit.per-minute}：同一個來源 IP 每分鐘最多幾次搜尋。</li>
 *   <li>{@code ratelimit.per-day}：整個網站每天（台灣時間）最多幾次搜尋。</li>
 * </ul>
 * 兩個值預設都是 0（不限制），所以本機執行完全不受影響；只有雲端用環境變數
 * RATELIMIT_PER_MINUTE／RATELIMIT_PER_DAY 打開。只計算帶查詢字串 q 的搜尋頁，首頁、圖片與 CSS 不算。
 */
@Component
public class PublicRateLimit extends OncePerRequestFilter {
    private static final Set<String> SEARCH_PATHS = Set.of("/search", "/images", "/pages", "/sites");
    private static final ZoneId TAIPEI = ZoneId.of("Asia/Taipei");
    private static final int MAX_TRACKED_IPS = 5000;

    private final int perMinute;
    private final int perDay;
    private final Clock clock;
    private final Map<String, Deque<Long>> recent = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Deque<Long>> eldest) {
            return size() > MAX_TRACKED_IPS;
        }
    };
    private LocalDate day;
    private int usedToday;

    @Autowired
    public PublicRateLimit(@Value("${ratelimit.per-minute:0}") int perMinute, @Value("${ratelimit.per-day:0}") int perDay) {
        this(perMinute, perDay, Clock.systemUTC());
    }

    PublicRateLimit(int perMinute, int perDay, Clock clock) {
        this.perMinute = Math.max(0, perMinute);
        this.perDay = Math.max(0, perDay);
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (perMinute == 0 && perDay == 0) return true;
        String q = request.getParameter("q");
        return !SEARCH_PATHS.contains(request.getRequestURI()) || q == null || q.isBlank();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String reason = tryAcquire(clientIp(request));
        if (reason == null) {
            chain.doFilter(request, response);
            return;
        }
        response.setStatus(429);
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Retry-After", "60");
        response.getOutputStream().write(page(reason).getBytes(StandardCharsets.UTF_8));
    }

    /** 回傳 null 代表可以搜尋；否則回傳被擋下的原因。 */
    synchronized String tryAcquire(String ip) {
        long now = clock.millis();
        LocalDate today = LocalDate.ofInstant(clock.instant(), TAIPEI);
        if (!today.equals(day)) {
            day = today;
            usedToday = 0;
        }
        if (perDay > 0 && usedToday >= perDay) {
            return "今天的公開搜尋次數（" + perDay + " 次）已經用完，明天（台灣時間 0 點後）再來試試。";
        }
        Deque<Long> times = recent.computeIfAbsent(ip, k -> new ArrayDeque<>());
        while (!times.isEmpty() && now - times.peekFirst() >= 60_000L) times.pollFirst();
        if (perMinute > 0 && times.size() >= perMinute) {
            return "搜尋太頻繁了：每分鐘最多 " + perMinute + " 次，請稍等一分鐘再試。";
        }
        times.addLast(now);
        usedToday++;
        return null;
    }

    private static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) return forwarded.split(",")[0].strip();
        return request.getRemoteAddr();
    }

    private static String page(String reason) {
        String safe = reason.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!DOCTYPE html><html lang=\"zh-Hant\"><head><meta charset=\"UTF-8\"><title>MemeDetective · 請稍候</title>"
                + "<link rel=\"stylesheet\" href=\"/style.css\"></head><body><main class=\"container\">"
                + "<h1>MemeDetective</h1><p class=\"hint\">" + safe + "</p><p><a href=\"/\">回首頁</a></p></main></body></html>";
    }
}
