package com.evfleet.host;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Bon cau hinh, doc tu bien moi truong va {@code app/.env}. Khong ghi mat khau trong code.
 *
 * <p>Ten truong viet hoa chinh la ten bien: {@code DATABASE_URL}, {@code CACHE_BACKEND},
 * {@code REDIS_URL}, {@code GRAPHHOPPER_URL}. Giong het ban Python de hai ban dung chung mot file.
 */
public record Settings(
        String databaseUrl, String cacheBackend, String redisUrl, String graphhopperUrl) {

    public static final String DEFAULT_GRAPHHOPPER_URL = "http://127.0.0.1:8989";
    /** Ten bien, dung ca khi doc {@code .env} lan khi doc {@code Environment} cua Spring. */
    public static final List<String> NAMES =
            List.of("DATABASE_URL", "CACHE_BACKEND", "REDIS_URL", "GRAPHHOPPER_URL");
    private static final Set<String> CACHE_BACKENDS = Set.of("memory", "redis");

    public static Settings load() {
        return of(EnvReader.read());
    }

    /** Bien de trong coi nhu khong khai bao, giong ban Python. */
    public static Settings of(Map<String, String> env) {
        String databaseUrl = value(env, "DATABASE_URL");
        String cacheBackend = value(env, "CACHE_BACKEND");
        String redisUrl = value(env, "REDIS_URL");
        String graphhopperUrl = value(env, "GRAPHHOPPER_URL");

        List<String> wrong = new ArrayList<>();
        if (databaseUrl == null
                || !(databaseUrl.startsWith("postgresql://") || databaseUrl.startsWith("postgres://"))) {
            wrong.add("DATABASE_URL");
        }
        if (cacheBackend == null) {
            cacheBackend = "memory";
        } else if (!CACHE_BACKENDS.contains(cacheBackend)) {
            wrong.add("CACHE_BACKEND");
        }
        boolean redisMalformed =
                redisUrl != null
                        && !(redisUrl.startsWith("redis://") || redisUrl.startsWith("rediss://"));
        boolean redisMissing = redisUrl == null && "redis".equals(cacheBackend);
        if (redisMalformed || redisMissing) {
            wrong.add("REDIS_URL");
        }
        if (graphhopperUrl == null) {
            graphhopperUrl = DEFAULT_GRAPHHOPPER_URL;
        } else if (!(graphhopperUrl.startsWith("http://") || graphhopperUrl.startsWith("https://"))) {
            wrong.add("GRAPHHOPPER_URL");
        }
        if (!wrong.isEmpty()) {
            // Chi neu TEN bien, khong neu gia tri.
            throw new SettingsException(
                    "Thiếu hoặc sai dạng: " + String.join(", ", wrong) + ". Xem mẫu trong .env.example.");
        }
        return new Settings(databaseUrl, cacheBackend, redisUrl, graphhopperUrl);
    }

    private static String value(Map<String, String> env, String name) {
        String found = env.get(name);
        return found == null || found.isBlank() ? null : found.strip();
    }

    @Override
    public String toString() {
        // Khong de chuoi ket noi lot vao log.
        return "Settings[cacheBackend=" + cacheBackend + ", graphhopperUrl=" + graphhopperUrl + "]";
    }
}
