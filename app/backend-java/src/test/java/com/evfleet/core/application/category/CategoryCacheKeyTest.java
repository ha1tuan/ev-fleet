package com.evfleet.core.application.category;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.shared.Digest;
import org.junit.jupiter.api.Test;

/**
 * Khoa cache phai <b>giong het</b> ban Python, vi hai ban dung chung mot cache Redis.
 *
 * <p>Hai chuoi bam duoi day lay tu chinh code Python:
 *
 * <pre>
 * PYTHONPATH=src python -c "import hashlib;
 * from core.application.category.dto import ListCategoriesInputDto;
 * q = ListCategoriesInputDto(page=1, page_size=20, sort_by='sort_order', sort_dir='asc');
 * print(q.model_dump_json(), hashlib.sha256(q.model_dump_json().encode()).hexdigest())"
 * </pre>
 */
class CategoryCacheKeyTest {

    @Test
    void json_giong_model_dump_json_cua_pydantic() {
        ListCategoriesQuery query = new ListCategoriesQuery(1, 20, null, "sort_order", "asc", null);
        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":1,\"page_size\":20,\"search\":null,\"sort_by\":\"sort_order\","
                                + "\"sort_dir\":\"asc\",\"group\":null}");
    }

    @Test
    void group_dung_sau_sort_dir_va_khong_escape_ky_tu_tieng_viet() {
        ListCategoriesQuery query =
                new ListCategoriesQuery(3, 5, "Trạm", "code", "desc", "station_category");
        assertThat(query.canonicalJson())
                .isEqualTo(
                        "{\"page\":3,\"page_size\":5,\"search\":\"Trạm\",\"sort_by\":\"code\","
                                + "\"sort_dir\":\"desc\",\"group\":\"station_category\"}");
    }

    @Test
    void bam_ra_dung_khoa_ma_ban_python_dung() {
        assertThat(
                        Digest.sha256Hex(
                                new ListCategoriesQuery(1, 20, null, "sort_order", "asc", null)
                                        .canonicalJson()))
                .isEqualTo("43a67eba570a82c7849769ce711734d969ee590071895d14b247cf2ce2f12be1");
        assertThat(
                        Digest.sha256Hex(
                                new ListCategoriesQuery(3, 5, "Trạm", "code", "desc", "station_category")
                                        .canonicalJson()))
                .isEqualTo("42260ccb8d4af776db7a3073de655cb7ea1572efa56a24106412f8846de07fd5");
    }

    @Test
    void khoa_cua_ward_va_category_khac_nhau_du_cung_trang() {
        // Hai module dung namespace rieng, nhung chuoi JSON cung phai khac vi co them group.
        assertThat(new ListCategoriesQuery(1, 20, null, "name", "asc", null).canonicalJson())
                .isNotEqualTo(
                        new com.evfleet.core.application.ward.ListWardsQuery(1, 20, null, "name", "asc")
                                .canonicalJson());
    }
}
