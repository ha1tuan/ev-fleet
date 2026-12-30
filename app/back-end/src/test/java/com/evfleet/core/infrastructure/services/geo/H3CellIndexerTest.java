package com.evfleet.core.infrastructure.services.geo;

import static org.assertj.core.api.Assertions.assertThat;

import com.evfleet.core.application.station.Cells;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * O H3 phai <b>giong het</b> ban Python, vi hai ban ghi vao cung cot {@code h3_res8},
 * {@code h3_res9} cua {@code core.station}.
 *
 * <p>Cac chuoi o duoi day lay tu chinh thu vien Python (h3 4.5.1):
 *
 * <pre>
 * python -c "import h3; print(h3.latlng_to_cell(21.02631, 105.85852, 8))"
 * </pre>
 */
class H3CellIndexerTest {

    private final H3CellIndexer indexer = new H3CellIndexer();

    @ParameterizedTest(name = "({0}, {1}) -> {2} / {3}")
    @CsvSource({
        "21.02631,105.85852,88415cb433fffff,89415cb4337ffff",
        "21.0,105.5,8841436d91fffff,8941436d903ffff",
        "-33.8688,151.2093,88be0e35cbfffff,89be0e35cbbffff",
    })
    void ra_dung_o_ma_thu_vien_python_tinh(double lat, double lng, String res8, String res9) {
        assertThat(indexer.cells(lat, lng)).isEqualTo(new Cells(res8, res9));
    }

    @Test
    void o_do_phan_giai_8_va_9_khac_nhau_va_dung_do_dai() {
        Cells cells = indexer.cells(21.02631, 105.85852);

        assertThat(cells.res8()).isNotEqualTo(cells.res9());
        // Dia chi H3 luon la 15 ky tu he 16 o cac do phan giai nay.
        assertThat(cells.res8()).hasSize(15);
        assertThat(cells.res9()).hasSize(15);
    }

    @Test
    void hai_toa_do_rat_gan_nhau_thi_cung_mot_o() {
        assertThat(indexer.cells(21.02631, 105.85852).res8())
                .isEqualTo(indexer.cells(21.026311, 105.858521).res8());
    }
}
