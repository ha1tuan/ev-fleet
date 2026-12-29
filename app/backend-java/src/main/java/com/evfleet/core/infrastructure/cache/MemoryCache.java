package com.evfleet.core.infrastructure.cache;

import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.TypeToken;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cache trong bo nho cua tien trinh, dung khi chua co Redis.
 *
 * <p>Moi tien trinh co cache rieng: chay hai ban song song thi ban nay khong biet ban kia vua ghi.
 * Luu JSON chu khong luu doi tuong, de nguoi goi sua ket qua cung khong lam doi gia tri trong cache
 * — giong ban Python.
 */
public final class MemoryCache implements Cache {

    private static final Logger log = LoggerFactory.getLogger(MemoryCache.class);
    private static final int MAX_ENTRIES = 1000;

    private record Entry(long expiresAtMillis, String json) {}

    private final JsonCodec codec;
    private final LongSupplier clock;
    private final Map<String, Entry> entries;
    private final Map<String, AtomicLong> versions = new LinkedHashMap<>();

    public MemoryCache(JsonCodec codec) {
        this(codec, System::currentTimeMillis);
    }

    MemoryCache(JsonCodec codec, LongSupplier clock) {
        this.codec = codec;
        this.clock = clock;
        this.entries =
                new LinkedHashMap<>(16, 0.75f, false) {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) {
                        return size() > MAX_ENTRIES;
                    }
                };
    }

    @Override
    public synchronized <T> T getOrLoad(
            String namespace, String key, TypeToken<T> type, int ttlSeconds, Supplier<T> load) {
        String full = namespace + '\u0000' + key;
        Entry entry = entries.get(full);
        if (entry != null && clock.getAsLong() < entry.expiresAtMillis()) {
            try {
                return codec.decode(entry.json(), type.type());
            } catch (RuntimeException exc) {
                log.warn("gia tri cache {} sai dang, doc database", namespace);
            }
        }
        long version = version(namespace).get();
        T value = load.get();
        // Co nguoi ghi trong luc doc database thi gia tri nay co the da cu.
        if (version == version(namespace).get()) {
            entries.remove(full); // de gia tri moi nam cuoi, bi xoa sau cung
            entries.put(full, new Entry(clock.getAsLong() + ttlSeconds * 1000L, codec.encode(value)));
        }
        return value;
    }

    @Override
    public synchronized void invalidate(String... namespaces) {
        Set<String> dropped = Set.of(namespaces);
        dropped.forEach(namespace -> version(namespace).incrementAndGet());
        entries.keySet()
                .removeIf(key -> dropped.contains(key.substring(0, key.indexOf('\u0000'))));
    }

    private AtomicLong version(String namespace) {
        return versions.computeIfAbsent(namespace, name -> new AtomicLong());
    }
}
