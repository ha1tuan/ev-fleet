package com.evfleet.core.application.station;

import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import com.evfleet.core.application.shared.ReadService;
import com.evfleet.core.application.shared.ports.Cache;
import com.evfleet.core.application.shared.ports.Transactor;
import com.evfleet.core.application.shared.ports.TypeToken;
import com.evfleet.core.domain.station.Simulation;
import com.evfleet.core.domain.station.Tiles;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

/**
 * Doc tram.
 *
 * <p><b>Khong bat cache</b>: danh sach va chi tiet deu co so cho trong, so nay doi moi 10 phut va
 * khong duoc cache. Vi the {@code cacheTtlSeconds} la {@code null}.
 */
public final class StationService extends ReadService<ListStationsQuery, StationListItem>
        implements StationUseCase {

    private static final TypeToken<Page<StationListItem>> PAGE_TYPE = new TypeToken<>() {};

    private final StationRepository repository;
    private final Transactor transactor;
    private final CellIndexer cells;
    private final Clock clock;

    public StationService(
            StationRepository repository,
            Transactor transactor,
            Cache cache,
            CellIndexer cells,
            Clock clock) {
        super(repository, transactor, cache, "", null);
        this.repository = repository;
        this.transactor = transactor;
        this.cells = cells;
        this.clock = clock;
    }

    @Override
    protected TypeToken<Page<StationListItem>> pageType() {
        return PAGE_TYPE;
    }

    @Override
    public StationDetail detail(UUID id) {
        return repository.detail(id);
    }

    @Override
    public StationTile tile(int z, int x, int y, List<String> categories) {
        Tiles.check(z, x, y);
        // Tinh truoc khi doc: neu so doi giua chung thi o cu cung chi song them vai giay.
        int maxAge = Simulation.secondsToNextSlot(clock.instant());
        return new StationTile(repository.tile(z, x, y, categories), maxAge);
    }

    @Override
    public IdResult create(CreateStationCommand command) {
        CreateStationCommand withCells = command.withCells(cellsOf(command.lat(), command.lng()));
        return transactor.inTx(() -> new IdResult(repository.create(withCells)));
    }

    @Override
    public IdResult update(UUID id, UpdateStationCommand command) {
        UpdateStationCommand withCells = command.withCells(cellsOf(command.lat(), command.lng()));
        return transactor.inTx(() -> new IdResult(repository.update(id, withCells)));
    }

    @Override
    public IdResult setStatus(UUID id, String status) {
        return transactor.inTx(() -> new IdResult(repository.setStatus(id, status)));
    }

    @Override
    public IdResult delete(UUID id, String deletedBy) {
        return transactor.inTx(() -> new IdResult(repository.softDelete(id, deletedBy)));
    }

    /** O H3 luon tinh lai tu toa do, khong tin gia tri client gui len. */
    private Cells cellsOf(double lat, double lng) {
        return cells.cells(lat, lng);
    }
}
