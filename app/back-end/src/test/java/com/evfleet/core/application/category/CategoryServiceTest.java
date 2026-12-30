package com.evfleet.core.application.category;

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
class CategoryServiceTest {

    private static final ListCategoriesQuery QUERY =
            new ListCategoriesQuery(1, 20, null, "sort_order", "asc", null);

    private static final class FakeRepository implements CategoryRepository {
        int calls;

        @Override
        public Page<CategoryListItem> list(ListCategoriesQuery query) {
            calls++;
            return new Page<>(
                    List.of(
                            new CategoryListItem(
                                    UUID.randomUUID(), "vehicle_type", "car", "Xe ô tô", null, 2, true)),
                    1,
                    20,
                    1);
        }
    }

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
        CategoryService service =
                new CategoryService(repository, new FakeTransactor(), new FakeCache());

        service.list(QUERY);
        service.list(QUERY);

        assertThat(repository.calls).isEqualTo(1);
    }

    @Test
    void dung_dung_namespace_va_khoa_list() {
        FakeCache cache = new FakeCache();
        new CategoryService(new FakeRepository(), new FakeTransactor(), cache).list(QUERY);

        assertThat(cache.keys)
                .containsExactly(
                        "category/list:43a67eba570a82c7849769ce711734d969ee590071895d14b247cf2ce2f12be1");
    }

    @Test
    void doi_group_thi_khoa_khac_nhau() {
        FakeCache cache = new FakeCache();
        CategoryService service =
                new CategoryService(new FakeRepository(), new FakeTransactor(), cache);

        service.list(QUERY);
        service.list(new ListCategoriesQuery(1, 20, null, "sort_order", "asc", "vehicle_type"));

        assertThat(cache.keys).hasSize(2).doesNotHaveDuplicates();
    }

    @Test
    void trong_transaction_thi_khong_dung_cache() {
        FakeRepository repository = new FakeRepository();
        FakeCache cache = new FakeCache();
        FakeTransactor transactor = new FakeTransactor();
        transactor.active = true;

        CategoryService service = new CategoryService(repository, transactor, cache);
        service.list(QUERY);
        service.list(QUERY);

        assertThat(repository.calls).isEqualTo(2);
        assertThat(cache.keys).isEmpty();
    }
}
