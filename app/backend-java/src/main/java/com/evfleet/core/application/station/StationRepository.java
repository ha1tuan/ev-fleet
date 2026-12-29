package com.evfleet.core.application.station;

import com.evfleet.core.application.shared.ports.ReadRepository;
import java.util.List;
import java.util.UUID;

/** Interface kho du lieu cua tram, phan chi doc. {@code infrastructure} hien thuc. */
public interface StationRepository extends ReadRepository<ListStationsQuery, StationListItem> {

    /** Khong co tram thi bao {@code StationNotFoundException}. */
    StationDetail detail(UUID id);

    /** Byte cua o MVT; mang rong nghia la o khong co tram. */
    byte[] tile(int z, int x, int y, List<String> categories);
}
