package com.evfleet.core.application.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.shared.Digest;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Khoa cache phai giong ban Python <b>tung byte</b>, vi hai ban dung chung mot cache Redis.
 *
 * <p>Cac chuoi bam duoi day lay thang tu ban Python bang
 * {@code hashlib.sha256(dto.model_dump_json().encode()).hexdigest()}. Doi thu tu truong la test do.
 */
class ScenarioCacheKeyTest {

    private static final UUID SCENARIO = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

    @Test
    void kich_ban_mac_dinh_ra_dung_chuoi_json_cua_python() {
        ListScenariosQuery query =
                new ListScenariosQuery(1, 20, null, "updated_at", "desc", null, null);

        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":1,\"page_size\":20,\"search\":null,\"sort_by\":\"updated_at\","
                                + "\"sort_dir\":\"desc\",\"context_code\":null,\"is_active\":null}");
    }

    @Test
    void kich_ban_mac_dinh_ra_dung_chuoi_bam_cua_python() {
        ListScenariosQuery query =
                new ListScenariosQuery(1, 20, null, "updated_at", "desc", null, null);

        assertThat(Digest.sha256Hex(query.canonicalJson()))
                .isEqualTo("f13655b1fefaccdcdc241c4b96c509a32379f58465806951eecca7efa20ec549");
    }

    @Test
    void kich_ban_du_bo_loc_ra_dung_chuoi_bam_cua_python() {
        // Chu tieng Viet khong bi escape: Pydantic ghi UTF-8 nguyen ban.
        ListScenariosQuery query =
                new ListScenariosQuery(3, 5, "Tết", "name", "asc", "weekday", Boolean.TRUE);

        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":3,\"page_size\":5,\"search\":\"Tết\",\"sort_by\":\"name\","
                                + "\"sort_dir\":\"asc\",\"context_code\":\"weekday\","
                                + "\"is_active\":true}");
        assertThat(Digest.sha256Hex(query.canonicalJson()))
                .isEqualTo("7582b30eded23b32845126e865dc2904f68be5cba862d9e33dbcbaa04e4b524a");
    }

    @Test
    void su_kien_ra_dung_chuoi_bam_cua_python() {
        // scenario_id dung sau sort_dir trong DTO (khac thu tu bao loi cua request).
        ListScenarioEventsQuery query =
                new ListScenarioEventsQuery(1, 20, null, "starts_at", "asc", SCENARIO);

        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":1,\"page_size\":20,\"search\":null,\"sort_by\":\"starts_at\","
                                + "\"sort_dir\":\"asc\","
                                + "\"scenario_id\":\"00000000-0000-0000-0000-0000000000aa\"}");
        assertThat(Digest.sha256Hex(query.canonicalJson()))
                .isEqualTo("e6e39a1a49f7a4947fc8bcd827302e18acb710c148631079f21d7ed1923b19d3");
    }
}
