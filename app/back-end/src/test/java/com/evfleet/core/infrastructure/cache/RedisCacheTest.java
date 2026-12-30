package com.evfleet.core.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.application.ward.WardListItem;
import io.lettuce.core.RedisClient;
import io.lettuce.core.RedisURI;
import io.lettuce.core.api.StatefulRedisConnection;
import io.lettuce.core.api.sync.RedisCommands;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.EnabledIfDockerAvailable;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cache Redis, <b>kiem ca viec dung chung khoa voi ban Python</b>.
 *
 * <p>Dung cung anh Redis voi {@code app/docker-compose.yml}.
 */
@EnabledIfDockerAvailable
class RedisCacheTest {

    private static final TypeToken<Page<WardListItem>> TYPE = new TypeToken<>() {};
    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private static GenericContainer<?> redis;
    private static RedisClient client;
    private static StatefulRedisConnection<String, String> direct;

    private final JsonCodec codec =
            new JsonCodec(
                    JsonMapper.builder().propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE).build());
    private RedisCache cache;

    @BeforeAll
    static void start() {
        redis = new GenericContainer<>(DockerImageName.parse("redis:8-alpine")).withExposedPorts(6379);
        redis.start();
        RedisURI uri = RedisURI.create(redis.getHost(), redis.getMappedPort(6379));
        uri.setTimeout(Duration.ofMillis(500));
        client = RedisClient.create(uri);
        direct = client.connect();
    }

    @AfterAll
    static void stop() {
        if (direct != null) {
            direct.close();
        }
        if (client != null) {
            client.shutdown();
        }
        if (redis != null) {
            redis.stop();
        }
    }

    @BeforeEach
    void setUp() {
        direct.sync().flushall();
        cache = new RedisCache(RedisClient.create(RedisURI.create(redis.getHost(), redis.getMappedPort(6379))), codec);
    }

    private static Page<WardListItem> page(String name) {
        return new Page<>(List.of(new WardListItem(ID, name)), 1, 20, 1);
    }

    @Test
    void lan_hai_lay_tu_cache() {
        AtomicInteger calls = new AtomicInteger();
        for (int time = 0; time < 2; time++) {
            cache.getOrLoad("ward", "list:a", TYPE, 60, () -> {
                calls.incrementAndGet();
                return page("Phường Ba Đình");
            });
        }
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void dat_khoa_dung_nhu_ban_python() {
        cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> page("Phường Ba Đình"));
        RedisCommands<String, String> redisCommands = direct.sync();

        String version = redisCommands.get("evfleet:cache:ward:version");
        assertThat(version).as("khoa phien ban").isNotNull().hasSize(32);
        assertThat(redisCommands.keys("evfleet:cache:ward:*"))
                .contains("evfleet:cache:ward:" + version + ":list:abc");
    }

    @Test
    void gia_tri_co_thoi_han_song() {
        cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> page("A"));
        String version = direct.sync().get("evfleet:cache:ward:version");

        assertThat(direct.sync().ttl("evfleet:cache:ward:" + version + ":list:abc"))
                .isBetween(1L, 60L);
    }

    @Test
    void doc_duoc_gia_tri_do_ban_python_ghi() {
        // Chuoi nay lay tu PageDto[WardListItemDto].model_dump_json() cua ban Python.
        String fromPython =
                "{\"items\":[{\"id\":\"11111111-1111-1111-1111-111111111111\",\"name\":\"Phường Ba Đình\"}],"
                        + "\"page\":1,\"page_size\":20,\"total\":1}";
        // Dat dung khoa ma ban Java se tim: lay phien ban hien co, hoac tao phien ban moi.
        cache.getOrLoad("ward", "list:khac", TYPE, 60, () -> page("khac"));
        String version = direct.sync().get("evfleet:cache:ward:version");
        direct.sync().set("evfleet:cache:ward:" + version + ":list:abc", fromPython);

        Page<WardListItem> read =
                cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> page("khong duoc goi"));

        assertThat(read.total()).isEqualTo(1);
        assertThat(read.pageSize()).isEqualTo(20);
        assertThat(read.items()).containsExactly(new WardListItem(ID, "Phường Ba Đình"));
    }

    @Test
    void ghi_ra_dung_dang_json_ma_ban_python_doc_duoc() {
        cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> page("Phường Ba Đình"));
        String version = direct.sync().get("evfleet:cache:ward:version");
        String raw = direct.sync().get("evfleet:cache:ward:" + version + ":list:abc");

        assertThat(raw)
                .isEqualTo(
                        "{\"items\":[{\"id\":\"11111111-1111-1111-1111-111111111111\",\"name\":\"Phường Ba Đình\"}],"
                                + "\"page\":1,\"page_size\":20,\"total\":1}");
    }

    @Test
    void lam_moi_thi_doi_phien_ban_va_doc_lai_database() {
        cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> page("A"));
        String before = direct.sync().get("evfleet:cache:ward:version");

        cache.invalidate("ward");

        assertThat(direct.sync().get("evfleet:cache:ward:version")).isNotEqualTo(before);
        AtomicInteger calls = new AtomicInteger();
        cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> {
            calls.incrementAndGet();
            return page("A");
        });
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void gia_tri_sai_dang_thi_doc_database_chu_khong_bao_loi() {
        cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> page("A"));
        String version = direct.sync().get("evfleet:cache:ward:version");
        direct.sync().set("evfleet:cache:ward:" + version + ":list:abc", "{khong phai json}");

        AtomicInteger calls = new AtomicInteger();
        Page<WardListItem> read =
                cache.getOrLoad("ward", "list:abc", TYPE, 60, () -> {
                    calls.incrementAndGet();
                    return page("B");
                });

        assertThat(calls.get()).isEqualTo(1);
        assertThat(read.items().get(0).name()).isEqualTo("B");
    }

    @Test
    void redis_chet_thi_doc_thang_database() {
        // Cong 1 khong co ai nghe.
        RedisURI dead = RedisURI.create("127.0.0.1", 1);
        dead.setTimeout(Duration.ofMillis(200));
        RedisCache broken = new RedisCache(RedisClient.create(dead), codec);

        AtomicInteger calls = new AtomicInteger();
        Page<WardListItem> read =
                broken.getOrLoad("ward", "list:abc", TYPE, 60, () -> {
                    calls.incrementAndGet();
                    return page("tu database");
                });

        assertThat(calls.get()).isEqualTo(1);
        assertThat(read.items().get(0).name()).isEqualTo("tu database");
    }
}
