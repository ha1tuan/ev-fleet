package com.evfleet.core.application.shared.ports;

import java.util.function.Supplier;

/**
 * Cache cho phan doc.
 *
 * <p><b>Cache hong khong duoc lam hong request:</b> khi do doc thang database bang {@code load}.
 */
public interface Cache {

    <T> T getOrLoad(String namespace, String key, TypeToken<T> type, int ttlSeconds, Supplier<T> load);

    /** Bo moi gia tri da luu cua cac namespace. */
    void invalidate(String... namespaces);
}
