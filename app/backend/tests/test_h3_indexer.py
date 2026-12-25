"""Tính ô H3 cho trạm nhập tay."""

from core.infrastructure.services.geo.h3_indexer import H3CellIndexer


def test_cells_are_h3_res8_and_res9() -> None:
    res8, res9 = H3CellIndexer().cells(21.0285, 105.8542)
    # Ký tự thứ hai của mã H3 là độ phân giải, 8 và 9.
    assert (res8[1], res9[1]) == ("8", "9")
    assert len(res8) == 15 and len(res9) == 15


def test_nearby_points_share_the_coarse_cell() -> None:
    cells = H3CellIndexer()
    assert cells.cells(21.0285, 105.8542)[0] == cells.cells(21.0286, 105.8543)[0]


def test_far_points_differ() -> None:
    cells = H3CellIndexer()
    assert cells.cells(21.0285, 105.8542) != cells.cells(10.7769, 106.7009)
