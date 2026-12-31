package com.evfleet.core.application.station;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.shared.Digest;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Module tram chua bat cache, nhung chuoi JSON van phai giong {@code ListStationsInputDto} cua ban
 * Python — bat cache len la hai ban dung chung khoa duoc ngay.
 *
 * <p>Hai chuoi bam lay tu chinh code Python ({@code model_dump_json()} roi sha256).
 */
class StationQueryTest {

    @Test
    void json_giong_model_dump_json_cua_pydantic() {
        ListStationsQuery query =
                new ListStationsQuery(1, 20, null, "name", "asc", null, null, null, null, null, null);

        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":1,\"page_size\":20,\"search\":null,\"sort_by\":\"name\","
                                + "\"sort_dir\":\"asc\",\"kind\":null,\"vehicle_type\":null,"
                                + "\"has_free\":null,\"near_lat\":null,\"near_lng\":null,"
                                + "\"categories\":null}");
        assertThat(Digest.sha256Hex(query.canonicalJson()))
                .isEqualTo("db06efbc7fc80e3458fa33408e26b7389ce9e828336e86520cdf858c9b48b196");
    }

    @Test
    void du_bo_loc_thi_van_giong_tung_byte() {
        ListStationsQuery query =
                new ListStationsQuery(
                        2,
                        5,
                        "Ba Đình",
                        "distance",
                        "desc",
                        "charging",
                        "car",
                        Boolean.TRUE,
                        21.0,
                        105.5,
                        List.of("swap", "charging_car"));

        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":2,\"page_size\":5,\"search\":\"Ba Đình\",\"sort_by\":\"distance\","
                                + "\"sort_dir\":\"desc\",\"kind\":\"charging\",\"vehicle_type\":\"car\","
                                + "\"has_free\":true,\"near_lat\":21.0,\"near_lng\":105.5,"
                                + "\"categories\":[\"swap\",\"charging_car\"]}");
        assertThat(Digest.sha256Hex(query.canonicalJson()))
                .isEqualTo("60b271320a3856dd408a789949c70385c7d1e210f5c8f21eb578716ccfbbca4b");
    }

    @Test
    void has_free_false_ghi_la_false_chu_khong_phai_False() {
        ListStationsQuery query =
                new ListStationsQuery(
                        1, 20, null, "name", "asc", null, null, Boolean.FALSE, null, null, null);

        assertThat(query.canonicalJson()).contains("\"has_free\":false");
    }

    @Test
    void mang_mot_phan_tu_khong_co_khoang_trang() {
        ListStationsQuery query =
                new ListStationsQuery(
                        1, 20, null, "name", "asc", null, null, null, null, null, List.of("swap"));

        assertThat(query.canonicalJson()).contains("\"categories\":[\"swap\"]");
    }
}
