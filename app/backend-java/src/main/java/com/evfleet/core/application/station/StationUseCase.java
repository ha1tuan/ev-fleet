package com.evfleet.core.application.station;

import com.evfleet.core.application.shared.Page;
import java.util.List;
import java.util.UUID;

/** Interface use case cua tram, phan chi doc. Tang {@code api} goi vao day. */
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
}
