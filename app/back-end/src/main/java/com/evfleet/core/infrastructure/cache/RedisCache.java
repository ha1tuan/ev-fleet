package com.evfleet.core.infrastructure.cache;

import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.TypeToken;
import io.lettuce.core.RedisClient;
import io.lettuce.core.SetArgs;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.util.UUID;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Cache bang Redis, <b>dung chung khoa voi ban Python</b>.
 *
 * <p>Moi namespace co mot khoa phien ban, va phien ban nam trong khoa cua moi gia tri. Lam moi la
 * doi phien ban: gia tri cu khong con duoc doc toi va tu mat khi het han.
 *
 * <pre>
 * evfleet:cache:&lt;namespace&gt;:version          -> ma phien ban
 * evfleet:cache:&lt;namespace&gt;:&lt;phien ban&gt;:&lt;khoa&gt; -> gia tri JSON
 * </pre>
 *
 * <p>Redis hong khong duoc lam hong request: moi loi deu quay ve doc thang database.
 */
public final class RedisCache implements Cache, AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(RedisCache.class);
    /** Giong {@code PREFIX} cua ban Python. Doi chuoi nay la hai ban khong dung chung cache nua. */
    private static final String PREFIX = "evfleet:cache";

    private final RedisClient client;
    private final JsonCodec codec;
    private volatile StatefulRedisConnection<String, String> connection;

    public RedisCache(RedisClient client, JsonCodec codec) {
        this.client = client;
        this.codec = codec;
    }

    @Override
    public <T> T getOrLoad(
            String namespace, String key, TypeToken<T> type, int ttlSeconds, Supplier<T> load) {
        RedisCommands<String, String> redis = commands();
        if (redis == null) {
            return load.get();
        }
        String full;
        String raw;
        try {
            // Lay phien ban truoc khi doc database: co nguoi ghi trong luc doc thi gia tri cu nam
            // lai o phien ban cu.
            full = valueKey(namespace, version(redis, namespace), key);
            raw = redis.get(full);
        } catch (RuntimeException exc) {
            log.warn("khong doc duoc cache {}, doc database", namespace, exc);
            return load.get();
        }
        if (raw != null) {
            try {
                return codec.decode(raw, type.type());
            } catch (RuntimeException exc) {
                log.warn("gia tri cache {} sai dang, doc database", full);
            }
        }
        T value = load.get();
        try {
            redis.set(full, codec.encode(value), SetArgs.Builder.ex(ttlSeconds));
        } catch (RuntimeException exc) {
            log.warn("khong ghi duoc cache {}", namespace, exc);
        }
        return value;
    }

    @Override
    public void invalidate(String... namespaces) {
        RedisCommands<String, String> redis = commands();
        if (redis == null) {
            log.error("khong lam moi duoc cache, du lieu cu con toi khi het han");
            return;
        }
        for (String namespace : namespaces) {
            try {
                redis.set(versionKey(namespace), newVersion());
            } catch (RuntimeException exc) {
                log.error("khong lam moi duoc cache {}, du lieu cu con toi khi het han", namespace, exc);
            }
        }
    }

    private String version(RedisCommands<String, String> redis, String namespace) {
        String key = versionKey(namespace);
        String version = redis.get(key);
        if (version == null) {
            // NX de hai request cung luc dung chung mot phien ban.
            redis.set(key, newVersion(), SetArgs.Builder.nx());
            version = redis.get(key);
        }
        return version;
    }

    /** Ket noi lan dau khi can, de Redis chet khong lam API khong khoi dong duoc. */
    private RedisCommands<String, String> commands() {
        StatefulRedisConnection<String, String> current = connection;
        if (current == null || !current.isOpen()) {
            synchronized (this) {
                if (connection == null || !connection.isOpen()) {
                    try {
                        connection = client.connect();
                    } catch (RuntimeException exc) {
                        log.warn("khong noi duoc toi Redis, doc database", exc);
                        return null;
                    }
                }
                current = connection;
            }
        }
        return current.sync();
    }

    private static String newVersion() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    static String versionKey(String namespace) {
        return PREFIX + ':' + namespace + ":version";
    }

    static String valueKey(String namespace, String version, String key) {
        return PREFIX + ':' + namespace + ':' + version + ':' + key;
    }

    @Override
    public void close() {
        StatefulRedisConnection<String, String> current = connection;
        if (current != null) {
            current.close();
        }
        client.shutdown();
    }
}
