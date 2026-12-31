package com.evfleet.core.application.ward;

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
 * from core.application.ward.dto import ListWardsInputDto;
 * q = ListWardsInputDto(page=1, page_size=20, sort_by='name', sort_dir='asc');
 * print(q.model_dump_json(), hashlib.sha256(q.model_dump_json().encode()).hexdigest())"
 * </pre>
 */
class WardCacheKeyTest {

    @Test
    void json_giong_model_dump_json_cua_pydantic() {
        ListWardsQuery query = new ListWardsQuery(1, 20, null, "name", "asc");
        assertThat(query.canonicalJson())
                .isEqualTo("{\"page\":1,\"page_size\":20,\"search\":null,\"sort_by\":\"name\",\"sort_dir\":\"asc\"}");
    }

    @Test
    void khong_escape_ky_tu_tieng_viet() {
        ListWardsQuery query = new ListWardsQuery(2, 5, "Ba Đình", "name", "desc");
        assertThat(query.canonicalJson())
                .isEqualTo("{\"page\":2,\"page_size\":5,\"search\":\"Ba Đình\",\"sort_by\":\"name\",\"sort_dir\":\"desc\"}");
    }

    @Test
    void bam_ra_dung_khoa_ma_ban_python_dung() {
        assertThat(Digest.sha256Hex(new ListWardsQuery(1, 20, null, "name", "asc").canonicalJson()))
                .isEqualTo("089deb7d00d261c35af7e1249749c7c198af0925097f768089e29bcf9d60b3ed");
        assertThat(Digest.sha256Hex(new ListWardsQuery(2, 5, "Ba Đình", "name", "desc").canonicalJson()))
                .isEqualTo("0976062a27c512c233bf3711fae23a51afedec026ff064b63cbac53fd6f231ea");
    }

    @Test
    void escape_dau_nhay_va_ky_tu_dieu_khien() {
        ListWardsQuery query = new ListWardsQuery(1, 20, "a\"b\\c\nd", "name", "asc");
        assertThat(query.canonicalJson()).contains("\"search\":\"a\\\"b\\\\c\\nd\"");
    }
}
