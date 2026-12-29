package com.evfleet.core.application.station;

import com.evfleet.core.application.shared.ports.ReadRepository;
import java.util.List;
import java.util.UUID;

/** Interface kho du lieu cua tram. {@code infrastructure} hien thuc. */
public interface StationRepository extends ReadRepository<ListStationsQuery, StationListItem> {

    /** Khong co tram thi bao {@code StationNotFoundException}. */
    StationDetail detail(UUID id);

    /** Byte cua o MVT; mang rong nghia la o khong co tram. */
    byte[] tile(int z, int x, int y, List<String> categories);

    UUID create(CreateStationCommand command);

    /** Khong co tram thi bao {@code StationNotFoundException}. */
    UUID update(UUID id, UpdateStationCommand command);

    /** Khong co tram thi bao {@code StationNotFoundException}. */
    UUID setStatus(UUID id, String status);

    /** Danh dau da xoa, giu lai ban ghi. Khong co tram thi bao {@code StationNotFoundException}. */
    UUID softDelete(UUID id, String deletedBy);
}
