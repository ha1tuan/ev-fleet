package com.evfleet.core.infrastructure.cache;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.ward.WardListItem;
import com.evfleet.core.application.shared.ports.TypeToken;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.PropertyNamingStrategies;

class MemoryCacheTest {

    private static final TypeToken<Page<WardListItem>> TYPE = new TypeToken<>() {};

    private final AtomicLong now = new AtomicLong(0);
    private final JsonCodec codec =
            new JsonCodec(
                    JsonMapper.builder()
                            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                            .build());
    private final MemoryCache cache = new MemoryCache(codec, now::get);

    private Page<WardListItem> page(String name) {
        return new Page<>(List.of(new WardListItem(UUID.randomUUID(), name)), 1, 20, 1);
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
    void het_han_thi_doc_lai() {
        AtomicInteger calls = new AtomicInteger();
        cache.getOrLoad("ward", "list:a", TYPE, 60, () -> {
            calls.incrementAndGet();
            return page("A");
        });
        now.set(60_001);
        cache.getOrLoad("ward", "list:a", TYPE, 60, () -> {
            calls.incrementAndGet();
            return page("A");
        });
        assertThat(calls.get()).isEqualTo(2);
    }

    @Test
    void lam_moi_thi_bo_gia_tri_cua_dung_namespace_do() {
        cache.getOrLoad("ward", "list:a", TYPE, 60, () -> page("A"));
        cache.getOrLoad("category", "list:a", TYPE, 60, () -> page("B"));
        cache.invalidate("ward");

        AtomicInteger wardCalls = new AtomicInteger();
        AtomicInteger categoryCalls = new AtomicInteger();
        cache.getOrLoad("ward", "list:a", TYPE, 60, () -> {
            wardCalls.incrementAndGet();
            return page("A");
        });
        cache.getOrLoad("category", "list:a", TYPE, 60, () -> {
            categoryCalls.incrementAndGet();
            return page("B");
        });

        assertThat(wardCalls.get()).isEqualTo(1);
        assertThat(categoryCalls.get()).isZero();
    }

    @Test
    void gia_tri_lay_ra_giong_gia_tri_dua_vao() {
        Page<WardListItem> original = page("Phường Cửa Nam");
        cache.getOrLoad("ward", "list:a", TYPE, 60, () -> original);
        Page<WardListItem> fromCache = cache.getOrLoad("ward", "list:a", TYPE, 60, () -> page("khac"));

        assertThat(fromCache).isEqualTo(original);
    }
}
