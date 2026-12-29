package com.evfleet.core.application.station;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.station.StationNotFoundException;
import com.evfleet.core.domain.station.TileOutOfRangeException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/** Use case cua tram: khong cache, kiem o ban do truoc khi doc, va moi lenh ghi mot transaction. */
class StationServiceTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final ListStationsQuery QUERY =
            new ListStationsQuery(1, 20, null, "name", "asc", null, null, null, null, null, null);
    private static final Clock FIXED =
            Clock.fixed(Instant.parse("2026-12-24T08:13:20Z"), ZoneOffset.UTC);

    private static final class FakeRepository implements StationRepository {
        int listCalls;
        int tileCalls;
        boolean missing;
        CreateStationCommand created;
        UpdateStationCommand updated;
        String statusSet;
        String deletedBy;
        /** Dung de kiem lenh ghi co chay trong transaction khong. */
        Supplier<Boolean> inTransaction = () -> false;

        boolean sawTransaction;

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

        @Override
        public UUID create(CreateStationCommand command) {
            sawTransaction = inTransaction.get();
            created = command;
            return NEW_ID;
        }

        @Override
        public UUID update(UUID id, UpdateStationCommand command) {
            sawTransaction = inTransaction.get();
            if (missing) {
                throw new StationNotFoundException();
            }
            updated = command;
            return id;
        }

        @Override
        public UUID setStatus(UUID id, String status) {
            sawTransaction = inTransaction.get();
            if (missing) {
                throw new StationNotFoundException();
            }
            statusSet = status;
            return id;
        }

        @Override
        public UUID softDelete(UUID id, String by) {
            sawTransaction = inTransaction.get();
            if (missing) {
                throw new StationNotFoundException();
            }
            deletedBy = by;
            return id;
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

    /** Transactor gia: ghi lai minh co dang mo transaction hay khong. */
    private static final class FakeTransactor implements Transactor {
        boolean open;

        @Override
        public <T> T inTx(Supplier<T> work) {
            open = true;
            try {
                return work.get();
            } finally {
                open = false;
            }
        }

        @Override
        public void inTx(Runnable work) {
            open = true;
            try {
                work.run();
            } finally {
                open = false;
            }
        }

        @Override
        public void onCommit(Runnable callback) {
            callback.run();
        }

        @Override
        public boolean active() {
            return open;
        }
    }

    /** Bo tinh o gia: tra o co the nhan ra, de kiem use case co tinh lai hay khong. */
    private static final class FakeIndexer implements CellIndexer {
        double lat;
        double lng;

        @Override
        public Cells cells(double lat, double lng) {
            this.lat = lat;
            this.lng = lng;
            return new Cells("o8-" + lat, "o9-" + lng);
        }
    }

    private FakeRepository repository = new FakeRepository();
    private FakeCache cache = new FakeCache();
    private FakeTransactor transactor = new FakeTransactor();
    private FakeIndexer indexer = new FakeIndexer();

    private StationService service() {
        repository.inTransaction = () -> transactor.active();
        return new StationService(repository, transactor, cache, indexer, FIXED);
    }

    private static CreateStationCommand createCommand() {
        return new CreateStationCommand(
                "Trạm mới",
                "charging",
                "operational",
                null,
                null,
                null,
                21.02631,
                105.85852,
                // Client co gui o H3 thi use case cung phai bo qua.
                "o-gia-mao",
                "o-gia-mao",
                "car",
                new BigDecimal("60"),
                2,
                null,
                null);
    }

    // Doc

    @Test
    void danh_sach_khong_bao_gio_di_qua_cache() {
        // So cho trong doi moi 10 phut nen khong duoc cache, khac han ward va category.
        service().list(QUERY);
        service().list(QUERY);

        assertThat(repository.listCalls).isEqualTo(2);
        assertThat(cache.keys).isEmpty();
    }

    @Test
    void chi_tiet_khong_co_thi_bao_loi_cua_mien_nghiep_vu() {
        repository.missing = true;

        assertThatThrownBy(() -> service().detail(ID)).isInstanceOf(StationNotFoundException.class);
    }

    @Test
    void o_ban_do_tra_them_so_giay_toi_moc_sau() {
        StationTile tile = service().tile(12, 2048, 2048, null);

        // 08:13:20 thi con 400 giay toi 08:20:00.
        assertThat(tile.maxAgeSeconds()).isEqualTo(400);
        assertThat(tile.content()).containsExactly(1, 2, 3);
    }

    @Test
    void o_ngoai_gioi_han_thi_khong_doc_database() {
        assertThatThrownBy(() -> service().tile(20, 1, 1, null))
                .isInstanceOf(TileOutOfRangeException.class);
        assertThat(repository.tileCalls).isZero();
    }

    // Ghi

    @Test
    void them_tram_tinh_lai_o_h3_tu_toa_do_va_bo_qua_gia_tri_client_gui() {
        IdResult result = service().create(createCommand());

        assertThat(result.id()).isEqualTo(NEW_ID);
        assertThat(indexer.lat).isEqualTo(21.02631);
        assertThat(indexer.lng).isEqualTo(105.85852);
        assertThat(repository.created.h3Res8()).isEqualTo("o8-21.02631");
        assertThat(repository.created.h3Res9()).isEqualTo("o9-105.85852");
    }

    @Test
    void sua_tram_cung_tinh_lai_o_h3() {
        UpdateStationCommand command =
                new UpdateStationCommand(
                        "Trạm sửa", "closed", null, null, null, 21.0, 105.5, "o-gia-mao", "o-gia-mao");

        service().update(ID, command);

        assertThat(repository.updated.h3Res8()).isEqualTo("o8-21.0");
        assertThat(repository.updated.h3Res9()).isEqualTo("o9-105.5");
    }

    @Test
    void moi_lenh_ghi_chay_trong_mot_transaction() {
        service().create(createCommand());
        assertThat(repository.sawTransaction).isTrue();

        repository = new FakeRepository();
        service().setStatus(ID, "closed");
        assertThat(repository.sawTransaction).isTrue();

        repository = new FakeRepository();
        service().delete(ID, "toi");
        assertThat(repository.sawTransaction).isTrue();
    }

    @Test
    void transaction_dong_lai_sau_khi_ghi_xong() {
        service().create(createCommand());

        assertThat(transactor.active()).isFalse();
    }

    @Test
    void doi_trang_thai_va_xoa_mem_truyen_dung_tham_so() {
        service().setStatus(ID, "closed");
        assertThat(repository.statusSet).isEqualTo("closed");

        repository = new FakeRepository();
        service().delete(ID, "nguoi-van-hanh");
        assertThat(repository.deletedBy).isEqualTo("nguoi-van-hanh");
    }

    @Test
    void sua_doi_trang_thai_va_xoa_tram_khong_co_thi_bao_loi() {
        repository.missing = true;
        StationService service = service();
        UpdateStationCommand command =
                new UpdateStationCommand("T", "closed", null, null, null, 21.0, 105.5, "", "");

        assertThatThrownBy(() -> service.update(ID, command))
                .isInstanceOf(StationNotFoundException.class);
        assertThatThrownBy(() -> service.setStatus(ID, "closed"))
                .isInstanceOf(StationNotFoundException.class);
        assertThatThrownBy(() -> service.delete(ID, "toi"))
                .isInstanceOf(StationNotFoundException.class);
    }
}
