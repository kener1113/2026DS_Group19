package tw.edu.nccu.memedetective;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

class PublicRateLimitTest {
    private static Clock clockAt(AtomicLong millis) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return Instant.ofEpochMilli(millis.get()); }
        };
    }

    @Test
    void limitsEachIpPerMinuteAndTheWholeSitePerDay() {
        AtomicLong now = new AtomicLong(Instant.parse("2026-12-12T03:00:00Z").toEpochMilli());
        PublicRateLimit limit = new PublicRateLimit(2, 3, clockAt(now));

        assertNull(limit.tryAcquire("1.1.1.1"));
        assertNull(limit.tryAcquire("1.1.1.1"));
        assertTrue(limit.tryAcquire("1.1.1.1").contains("每分鐘最多 2 次"));
        assertNull(limit.tryAcquire("2.2.2.2"));
        assertTrue(limit.tryAcquire("3.3.3.3").contains("3 次"));

        now.addAndGet(61_000L);
        assertNotNull(limit.tryAcquire("1.1.1.1"), "同一天的總額用完後，換分鐘也不能再搜尋");

        now.set(Instant.parse("2026-12-12T16:01:00Z").toEpochMilli()); // 台灣時間隔天 0:01
        assertNull(limit.tryAcquire("1.1.1.1"));
    }

    @Test
    void localRunsAndNonSearchPagesAreNeverLimited() {
        MockHttpServletRequest search = new MockHttpServletRequest("GET", "/images");
        search.setParameter("q", "郁方");
        MockHttpServletRequest home = new MockHttpServletRequest("GET", "/");
        MockHttpServletRequest css = new MockHttpServletRequest("GET", "/style.css");

        assertTrue(new PublicRateLimit(0, 0).shouldNotFilter(search));
        PublicRateLimit on = new PublicRateLimit(5, 100);
        assertTrue(!on.shouldNotFilter(search));
        assertTrue(on.shouldNotFilter(home));
        assertTrue(on.shouldNotFilter(css));
    }
}
