package com.evfleet.core.domain.station;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Gioi han o ban do. Phai trung {@code core/domain/station/tile.py} cua ban Python. */
class TilesTest {

    @ParameterizedTest(name = "z={0} x={1} y={2} duoc chap nhan")
    @CsvSource({
        "9,0,0",
        "9,511,511",
        "15,0,0",
        "15,32767,32767",
        "12,2048,2048",
    })
    void o_trong_gioi_han_thi_khong_bao_loi(int z, int x, int y) {
        assertThatCode(() -> Tiles.check(z, x, y)).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "z={0} x={1} y={2} bi tu choi")
    @CsvSource({
        "8,0,0",
        "16,0,0",
        "0,0,0",
        "12,-1,0",
        "12,0,-1",
        "12,4096,0",
        "12,0,4096",
        "9,512,0",
        "15,32768,0",
    })
    void o_ngoai_gioi_han_thi_bao_loi(int z, int x, int y) {
        assertThatThrownBy(() -> Tiles.check(z, x, y))
                .isInstanceOf(TileOutOfRangeException.class);
    }

    @Test
    void loi_mang_ma_va_cau_chu_giong_ban_python() {
        TileOutOfRangeException exc = new TileOutOfRangeException();

        assertThatCode(() -> {}).doesNotThrowAnyException();
        org.assertj.core.api.Assertions.assertThat(exc.code()).isEqualTo("TILE_OUT_OF_RANGE");
        org.assertj.core.api.Assertions.assertThat(exc.getMessage())
                .isEqualTo("Ô bản đồ nằm ngoài giới hạn.");
    }

    @Test
    void z_lon_khong_lam_tran_so() {
        // 1 << 31 tran int, nen phep tinh phai chay tren long.
        assertThatThrownBy(() -> Tiles.check(31, 0, 0)).isInstanceOf(TileOutOfRangeException.class);
    }
}
