package com.evfleet.core.application.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.station.StationNotFoundException;
import com.evfleet.core.domain.station.TileOutOfRangeException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Use case doc tram: khong cache, va kiem gioi han o ban do truoc khi doc database. */
class StationServiceTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final ListStationsQuery QUERY =
            new ListStationsQuery(1, 20, null, "name", "asc", null, null, null, null, null, null);
    private static final Clock FIXED =
            Clock.fixed(Instant.parse("2026-12-24T08:13:20Z"), ZoneOffset.UTC);

    private static final class FakeRepository implements StationRepository {
        int listCalls;
        int tileCalls;
        boolean missing;

        @Override
        public Page<StationListItem> list(ListStationsQuery query) {
            listCalls++;
            return new Page<>(
                    List.of(
                            new StationListItem(
                                    ID, "Trạm A", "charging", "operational", 21.0, 105.8, null, 2, 1, null)),
                    query.page(),
                    query.pageSize(),
                    1);
        }

        @Override
        public StationDetail detail(UUID id) {
            if (missing) {
                throw new StationNotFoundException();
            }
            return new StationDetail(
                    id, "Trạm A", "charging", "operational", 21.0, 105.8, null, null, null,
                    2, 1, 1, 0, 60.0, 60.0, false, 2, 0, null, true,
                    Instant.parse("2026-12-24T08:10:00Z"));
        }

        @Override
        public byte[] tile(int z, int x, int y, List<String> categories) {
            tileCalls++;
            return new byte[] {1, 2, 3};
        }
    }

    /** Cache gia: dem so lan bi goi, de chung minh module tram khong dung cache. */
    private static final class FakeCache implements Cache {
        final List<String> keys = new ArrayList<>();

        @Override
        public <T> T getOrLoad(
                String namespace, String key, TypeToken<T> type, int ttlSeconds, Supplier<T> load) {
            keys.add(namespace + '/' + key);
            return load.get();
        }

        @Override
        public void invalidate(String... namespaces) {}
    }

    private static final class FakeTransactor implements Transactor {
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
            return false;
        }
    }

    private StationService service(FakeRepository repository, FakeCache cache) {
        return new StationService(repository, new FakeTransactor(), cache, FIXED);
    }

    @Test
    void danh_sach_khong_bao_gio_di_qua_cache() {
        // So cho trong doi moi 10 phut nen khong duoc cache, khac han ward va category.
        FakeRepository repository = new FakeRepository();
        FakeCache cache = new FakeCache();

        service(repository, cache).list(QUERY);
        service(repository, cache).list(QUERY);

        assertThat(repository.listCalls).isEqualTo(2);
        assertThat(cache.keys).isEmpty();
    }

    @Test
    void chi_tiet_khong_co_thi_bao_loi_cua_mien_nghiep_vu() {
        FakeRepository repository = new FakeRepository();
        repository.missing = true;

        assertThatThrownBy(() -> service(repository, new FakeCache()).detail(ID))
                .isInstanceOf(StationNotFoundException.class);
    }

    @Test
    void o_ban_do_tra_them_so_giay_toi_moc_sau() {
        StationTile tile = service(new FakeRepository(), new FakeCache()).tile(12, 2048, 2048, null);

        // 08:13:20 thi con 400 giay toi 08:20:00.
        assertThat(tile.maxAgeSeconds()).isEqualTo(400);
        assertThat(tile.content()).containsExactly(1, 2, 3);
    }

    @Test
    void o_ngoai_gioi_han_thi_khong_doc_database() {
        FakeRepository repository = new FakeRepository();

        assertThatThrownBy(() -> service(repository, new FakeCache()).tile(20, 1, 1, null))
                .isInstanceOf(TileOutOfRangeException.class);
        assertThat(repository.tileCalls).isZero();
    }
}
