package tw.edu.nccu.memedetective.ranking;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.stereotype.Component;

/**
 * 後端共用的有界執行緒池（daemon 執行緒，具名方便除錯，並於 Spring 關閉時優雅釋放）。
 *
 * <p>取代原本在每次 HTTP 請求現場 {@code Executors.newFixedThreadPool}＋{@code shutdownNow} 的寫法，
 * 避免多人併發時執行緒數無上限成長與重複建立／銷毀 OS 執行緒的開銷。
 */
@Component
public class BackendExecutors {
    private static final int CRAWL_THREADS = 12;
    private static final int SITE_PAGE_THREADS = 16;
    private static final int SEARCH_THREADS = 6;
    private static final int TIMEOUT_THREADS = 2;

    private static final BackendExecutors FALLBACK = new BackendExecutors();

    private final ExecutorService crawlExecutor;
    private final ExecutorService sitePageExecutor;
    private final ExecutorService searchExecutor;
    private final ScheduledExecutorService timeoutScheduler;

    public BackendExecutors() {
        this.crawlExecutor = Executors.newFixedThreadPool(CRAWL_THREADS, daemonFactory("md-crawl-"));
        this.sitePageExecutor = Executors.newFixedThreadPool(SITE_PAGE_THREADS, daemonFactory("md-site-page-"));
        this.searchExecutor = Executors.newFixedThreadPool(SEARCH_THREADS, daemonFactory("md-search-"));
        this.timeoutScheduler = Executors.newScheduledThreadPool(TIMEOUT_THREADS, daemonFactory("md-timeout-"));
    }

    /** 供非 Spring 環境（例如純單元測試直接 new 元件）使用的共用 daemon 池，不阻礙 JVM 結束。 */
    public static BackendExecutors shared() {
        return FALLBACK;
    }

    public ExecutorService crawlExecutor() {
        return crawlExecutor;
    }

    /** 專供單站 BFS 同層子頁平行抓取使用的獨立執行緒池，避免與 {@link #crawlExecutor()} 互相等待造成死鎖。 */
    public ExecutorService sitePageExecutor() {
        return sitePageExecutor;
    }

    public ExecutorService searchExecutor() {
        return searchExecutor;
    }

    public ScheduledExecutorService timeoutScheduler() {
        return timeoutScheduler;
    }

    @PreDestroy
    public void shutdown() {
        crawlExecutor.shutdownNow();
        sitePageExecutor.shutdownNow();
        searchExecutor.shutdownNow();
        timeoutScheduler.shutdownNow();
    }

    private static ThreadFactory daemonFactory(String prefix) {
        AtomicInteger seq = new AtomicInteger(1);
        return r -> {
            Thread t = new Thread(r, prefix + seq.getAndIncrement());
            t.setDaemon(true);
            return t;
        };
    }
}
