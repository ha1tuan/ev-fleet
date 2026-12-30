package com.evfleet.core.application.station;

import com.evfleet.core.application.shared.IdResult;
import com.evfleet.core.application.shared.Page;
import java.util.List;
import java.util.UUID;

/** Interface use case cua tram. Tang {@code api} goi vao day. */
public interface StationUseCase {

    Page<StationListItem> list(ListStationsQuery query);

    /** Khong co tram thi bao {@code StationNotFoundException}. */
    StationDetail detail(UUID id);

    /**
     * O vector cua tram. O khong co tram thi {@code content} rong, van tra 200.
     *
     * <p>O ngoai gioi han thi bao {@code TileOutOfRangeException}.
     */
    StationTile tile(int z, int x, int y, List<String> categories);

    /** Them tram nhap tay. O H3 tinh tu {@code lat}, {@code lng}. */
    IdResult create(CreateStationCommand command);

    /** Sua tram, khong co thi bao {@code StationNotFoundException}. */
    IdResult update(UUID id, UpdateStationCommand command);

    /** Doi rieng trang thai, vi du dong hoac mo lai tram. */
    IdResult setStatus(UUID id, String status);

    /** Xoa mem: tram bien mat khoi moi duong doc nhung ban ghi van con. */
    IdResult delete(UUID id, String deletedBy);
}
