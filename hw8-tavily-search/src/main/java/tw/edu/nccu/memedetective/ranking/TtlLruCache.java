package tw.edu.nccu.memedetective.ranking;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * 執行緒安全的泛型 TTL + LRU 快取（單一共用實作，取代散落各處的重複快取程式碼）。
 *
 * <p>支援自訂 {@link LongSupplier} 時鐘以便單元測試驗證過期行為；不接受 null value（需快取缺席值時請包成 {@code Optional}）。
 */
public final class TtlLruCache<K, V> {
    private record CachedValue<V>(V value, long at) {}

    private final int max;
    private final long ttlMillis;
    private final LongSupplier clock;
    private final LinkedHashMap<K, CachedValue<V>> map;

    public TtlLruCache(int max, long ttlMillis, LongSupplier clock) {
        if (max <= 0) throw new IllegalArgumentException("max 必須大於 0");
        if (ttlMillis <= 0) throw new IllegalArgumentException("ttlMillis 必須大於 0");
        this.max = max;
        this.ttlMillis = ttlMillis;
        this.clock = clock;
        this.map = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, CachedValue<V>> eldest) {
                return size() > TtlLruCache.this.max;
            }
        };
    }

    public synchronized V get(K key) {
        CachedValue<V> e = map.get(key);
        if (e == null) return null;
        if (clock.getAsLong() - e.at() > ttlMillis) {
            map.remove(key);
            return null;
        }
        return e.value();
    }

    public synchronized void put(K key, V value) {
        if (key == null || value == null) return;
        map.put(key, new CachedValue<>(value, clock.getAsLong()));
    }

    public synchronized int size() {
        return map.size();
    }

    public synchronized void clear() {
        map.clear();
    }
}
