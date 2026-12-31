package com.evfleet.core.application.ward;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Use case chi doc: dung cache, nhung trong transaction thi khong. */
class WardServiceTest {

    private static final ListWardsQuery QUERY = new ListWardsQuery(1, 20, null, "name", "asc");

    /** Kho du lieu gia, dem so lan thuc su doc database. */
    private static final class FakeRepository implements WardRepository {
        int calls;

        @Override
        public Page<WardListItem> list(ListWardsQuery query) {
            calls++;
            return new Page<>(List.of(new WardListItem(UUID.randomUUID(), "Phường Ba Đình")), 1, 20, 1);
        }
    }

    /** Cache gia, giu nguyen hanh vi "co thi tra, khong thi doc roi luu". */
    private static final class FakeCache implements Cache {
        final Map<String, Object> stored = new HashMap<>();
        final List<String> keys = new ArrayList<>();

        @SuppressWarnings("unchecked")
        @Override
        public <T> T getOrLoad(
                String namespace, String key, TypeToken<T> type, int ttlSeconds, Supplier<T> load) {
            keys.add(namespace + '/' + key);
            return (T) stored.computeIfAbsent(namespace + '/' + key, name -> load.get());
        }

        @Override
        public void invalidate(String... namespaces) {
            stored.clear();
        }
    }

    private static final class FakeTransactor implements Transactor {
        boolean active;

        @Override
        public <T> T inTx(Supplier<T> work) {
            return work.get();
        }

        @Override
        public void inTx(Runnable work) {
            work.run();
        }

        @Override
        public void onCommit(Runnable callback) {
            callback.run();
        }

        @Override
        public boolean active() {
            return active;
        }
    }

    @Test
    void lan_hai_lay_tu_cache_chu_khong_doc_lai_database() {
        FakeRepository repository = new FakeRepository();
        WardService service = new WardService(repository, new FakeTransactor(), new FakeCache());

        service.list(QUERY);
        service.list(QUERY);

        assertThat(repository.calls).isEqualTo(1);
    }

    @Test
    void dung_dung_namespace_va_khoa_list() {
        FakeCache cache = new FakeCache();
        new WardService(new FakeRepository(), new FakeTransactor(), cache).list(QUERY);

        assertThat(cache.keys)
                .containsExactly(
                        "ward/list:089deb7d00d261c35af7e1249749c7c198af0925097f768089e29bcf9d60b3ed");
    }

    @Test
    void truy_van_khac_nhau_thi_khoa_khac_nhau() {
        FakeCache cache = new FakeCache();
        WardService service = new WardService(new FakeRepository(), new FakeTransactor(), cache);

        service.list(QUERY);
        service.list(new ListWardsQuery(2, 20, null, "name", "asc"));

        assertThat(cache.keys).hasSize(2).doesNotHaveDuplicates();
    }

    @Test
    void trong_transaction_thi_khong_dung_cache() {
        FakeRepository repository = new FakeRepository();
        FakeCache cache = new FakeCache();
        FakeTransactor transactor = new FakeTransactor();
        transactor.active = true;

        WardService service = new WardService(repository, transactor, cache);
        service.list(QUERY);
        service.list(QUERY);

        // Trong transaction co the doc thay du lieu chua commit, nen khong dua vao cache.
        assertThat(repository.calls).isEqualTo(2);
        assertThat(cache.keys).isEmpty();
    }
}
