package com.evfleet.core.application.scenario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.scenario.ScenarioEventTargetInvalidException;
import com.evfleet.core.domain.scenario.ScenarioEventTimeInvalidException;
import com.evfleet.core.domain.scenario.ScenarioNotFoundException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

/**
 * Use case cua kich ban: cache danh sach va chi tiet, moi lenh ghi mot transaction, va lam moi cache
 * <b>sau khi commit</b> cho ca namespace cua module kia.
 */
class ScenarioServiceTest {

    private static final UUID ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID NEW_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final ListScenariosQuery QUERY =
            new ListScenariosQuery(1, 20, null, "updated_at", "desc", null, null);
    private static final ListScenarioEventsQuery EVENT_QUERY =
            new ListScenarioEventsQuery(1, 20, null, "starts_at", "asc", ID);

    private static final class FakeRepository implements ScenarioRepository {
        int listCalls;
        int detailCalls;
        boolean missing;
        CreateScenarioCommand created;
        UpdateScenarioCommand updated;
        Boolean activeSet;
        UUID deleted;
        Supplier<Boolean> inTransaction = () -> false;
        boolean sawTransaction;

        @Override
        public Page<ScenarioListItem> list(ListScenariosQuery query) {
            listCalls++;
            return new Page<>(List.of(item()), query.page(), query.pageSize(), 1);
        }

        @Override
        public ScenarioDetail detail(UUID id) {
            detailCalls++;
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            return new ScenarioDetail(
                    id, "kb_a", "Kịch bản A", null, "normal_day", "Ngày thường", 100, 0, true,
                    List.of(), List.of(), Instant.EPOCH, Instant.EPOCH);
        }

        @Override
        public UUID create(CreateScenarioCommand command) {
            sawTransaction = inTransaction.get();
            created = command;
            return NEW_ID;
        }

        @Override
        public UUID update(UUID id, UpdateScenarioCommand command) {
            sawTransaction = inTransaction.get();
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            updated = command;
            return id;
        }

        @Override
        public UUID delete(UUID id) {
            sawTransaction = inTransaction.get();
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            deleted = id;
            return id;
        }

        @Override
        public UUID setActive(UUID id, boolean isActive) {
            sawTransaction = inTransaction.get();
            if (missing) {
                throw new ScenarioNotFoundException();
            }
            activeSet = isActive;
            return id;
        }

        private static ScenarioListItem item() {
            return new ScenarioListItem(
                    ID, "kb_a", "Kịch bản A", "normal_day", "Ngày thường", 100, 1, 1, 0, true,
                    Instant.EPOCH);
        }
    }

    private static final class FakeEventRepository implements ScenarioEventRepository {
        CreateScenarioEventCommand created;
        UpdateScenarioEventCommand updated;

        @Override
        public Page<ScenarioEventListItem> list(ListScenarioEventsQuery query) {
            return new Page<>(List.of(), query.page(), query.pageSize(), 0);
        }

        @Override
        public ScenarioEventDetail detail(UUID id) {
            return new ScenarioEventDetail(
                    id, ID, "demand_surge", "Tăng nhu cầu", null, LocalTime.of(1, 0),
                    LocalTime.of(2, 0), null, null, null, java.util.Map.of(), List.of(), true);
        }

        @Override
        public UUID create(CreateScenarioEventCommand command) {
            created = command;
            return NEW_ID;
        }

        @Override
        public UUID update(UUID id, UpdateScenarioEventCommand command) {
            updated = command;
            return id;
        }

        @Override
        public UUID delete(UUID id) {
            return id;
        }
    }

    /** Cache gia: ghi lai khoa da hoi va cac namespace da bi lam moi. */
    private static final class FakeCache implements Cache {
        final List<String> keys = new ArrayList<>();
        final List<String> invalidated = new ArrayList<>();

        @Override
        public <T> T getOrLoad(
                String namespace, String key, TypeToken<T> type, int ttlSeconds, Supplier<T> load) {
            keys.add(namespace + '/' + key);
            return load.get();
        }

        @Override
        public void invalidate(String... namespaces) {
            invalidated.addAll(List.of(namespaces));
        }
    }

    /** Transactor gia: chi chay {@code onCommit} khi transaction ngoai cung ket thuc. */
    private static final class FakeTransactor implements Transactor {
        boolean open;
        final List<Runnable> callbacks = new ArrayList<>();
        int commits;

        @Override
        public <T> T inTx(Supplier<T> work) {
            open = true;
            try {
                T value = work.get();
                commit();
                return value;
            } finally {
                open = false;
            }
        }

        @Override
        public void inTx(Runnable work) {
            inTx(
                    () -> {
                        work.run();
                        return null;
                    });
        }

        @Override
        public void onCommit(Runnable callback) {
            callbacks.add(callback);
        }

        @Override
        public boolean active() {
            return open;
        }

        private void commit() {
            commits++;
            callbacks.forEach(Runnable::run);
            callbacks.clear();
        }
    }

    private final FakeRepository repository = new FakeRepository();
    private final FakeEventRepository eventRepository = new FakeEventRepository();
    private final FakeCache cache = new FakeCache();
    private final FakeTransactor transactor = new FakeTransactor();

    private ScenarioService service() {
        repository.inTransaction = transactor::active;
        return new ScenarioService(repository, transactor, cache);
    }

    private ScenarioEventService eventService() {
        return new ScenarioEventService(eventRepository, transactor, cache);
    }

    // Doc

    @Test
    void danh_sach_di_qua_cache_voi_khoa_list() {
        service().list(QUERY);

        assertThat(cache.keys).hasSize(1);
        assertThat(cache.keys.get(0)).startsWith("scenario/list:");
        assertThat(repository.listCalls).isEqualTo(1);
    }

    @Test
    void chi_tiet_di_qua_cache_voi_khoa_detail_kem_id() {
        service().detail(ID);

        assertThat(cache.keys).containsExactly("scenario/detail:" + ID);
    }

    @Test
    void doc_trong_transaction_thi_khong_qua_cache() {
        ScenarioService service = service();

        // Trong transaction co the doc thay du lieu chua commit, nen khong duoc dua vao cache.
        transactor.inTx(
                () -> {
                    service.list(QUERY);
                    service.detail(ID);
                    return null;
                });

        assertThat(cache.keys).isEmpty();
        assertThat(repository.listCalls).isEqualTo(1);
        assertThat(repository.detailCalls).isEqualTo(1);
    }

    @Test
    void chi_tiet_khong_co_bao_khong_tim_thay() {
        repository.missing = true;

        assertThatThrownBy(() -> service().detail(ID))
                .isInstanceOf(ScenarioNotFoundException.class);
    }

    // Ghi

    @Test
    void them_chay_trong_transaction() {
        service().create(createCommand());

        assertThat(repository.sawTransaction).isTrue();
        assertThat(transactor.commits).isEqualTo(1);
    }

    @Test
    void them_tra_ve_id_moi() {
        assertThat(service().create(createCommand()).id()).isEqualTo(NEW_ID);
    }

    @Test
    void ghi_lam_moi_cache_cua_ca_hai_namespace() {
        // Xoa kich ban keo theo moi su kien cua no, nen danh sach su kien da luu cung cu theo.
        service().create(createCommand());

        assertThat(cache.invalidated).containsExactly("scenario", "scenario_event");
    }

    @Test
    void ghi_su_kien_lam_moi_ca_cache_kich_ban() {
        // Danh sach kich ban hien event_count nen ghi su kien lam so do cu theo.
        eventService().create(eventCommand(LocalTime.of(17, 0), LocalTime.of(19, 0)));

        assertThat(cache.invalidated).containsExactly("scenario_event", "scenario");
    }

    @Test
    void sua_kich_ban_khong_co_bao_khong_tim_thay() {
        repository.missing = true;

        assertThatThrownBy(() -> service().update(ID, updateCommand()))
                .isInstanceOf(ScenarioNotFoundException.class);
    }

    @Test
    void sua_that_bai_thi_khong_lam_moi_cache() {
        repository.missing = true;

        assertThatThrownBy(() -> service().update(ID, updateCommand()))
                .isInstanceOf(ScenarioNotFoundException.class);
        assertThat(cache.invalidated).isEmpty();
    }

    @Test
    void bat_tat_chay_trong_transaction_va_lam_moi_cache() {
        service().setActive(ID, true);

        assertThat(repository.activeSet).isTrue();
        assertThat(repository.sawTransaction).isTrue();
        assertThat(cache.invalidated).containsExactly("scenario", "scenario_event");
    }

    @Test
    void xoa_tra_ve_id_da_xoa() {
        assertThat(service().delete(ID).id()).isEqualTo(ID);
        assertThat(repository.deleted).isEqualTo(ID);
    }

    // Luat nghiep vu cua su kien chay truoc khi ghi

    @Test
    void su_kien_sai_gio_bi_chan_truoc_khi_xuong_database() {
        assertThatThrownBy(
                        () ->
                                eventService()
                                        .create(eventCommand(LocalTime.of(19, 0), LocalTime.of(17, 0))))
                .isInstanceOf(ScenarioEventTimeInvalidException.class);
        assertThat(eventRepository.created).isNull();
    }

    @Test
    void su_kien_sai_muc_tieu_bi_chan_truoc_khi_xuong_database() {
        CreateScenarioEventCommand command =
                new CreateScenarioEventCommand(
                        ID, "station_down", null, LocalTime.of(17, 0), LocalTime.of(19, 0), null,
                        null, "{}", List.of(), true);

        assertThatThrownBy(() -> eventService().create(command))
                .isInstanceOf(ScenarioEventTargetInvalidException.class);
        assertThat(eventRepository.created).isNull();
    }

    @Test
    void sua_su_kien_cung_kiem_luat_nghiep_vu() {
        assertThatThrownBy(
                        () ->
                                eventService()
                                        .update(
                                                ID,
                                                updateEventCommand(
                                                        LocalTime.of(19, 0), LocalTime.of(17, 0))))
                .isInstanceOf(ScenarioEventTimeInvalidException.class);
        assertThat(eventRepository.updated).isNull();
    }

    @Test
    void danh_sach_su_kien_di_qua_cache_cua_namespace_rieng() {
        eventService().list(EVENT_QUERY);

        assertThat(cache.keys).hasSize(1);
        assertThat(cache.keys.get(0)).startsWith("scenario_event/list:");
    }

    private static CreateScenarioCommand createCommand() {
        return new CreateScenarioCommand(
                "kb_a", "Kịch bản A", null, "normal_day", 100, false, "{\"car\":150}", List.of());
    }

    private static UpdateScenarioCommand updateCommand() {
        return new UpdateScenarioCommand(
                "kb_a", "Kịch bản A", null, "normal_day", 100, false, "{\"car\":150}", List.of());
    }

    private static CreateScenarioEventCommand eventCommand(LocalTime startsAt, LocalTime endsAt) {
        return new CreateScenarioEventCommand(
                ID, "demand_surge", null, startsAt, endsAt, null, new BigDecimal("2"), "{}",
                List.of(), true);
    }

    private static UpdateScenarioEventCommand updateEventCommand(
            LocalTime startsAt, LocalTime endsAt) {
        return new UpdateScenarioEventCommand(
                ID, "demand_surge", null, startsAt, endsAt, null, new BigDecimal("2"), "{}",
                List.of(), true);
    }
}
