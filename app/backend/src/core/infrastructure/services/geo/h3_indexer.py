"""Tính ô H3 bằng thư viện h3. Nơi duy nhất trong backend import h3."""

import h3

from core.application.station.ports_out import CellIndexer

RES_COARSE = 8
RES_FINE = 9


class H3CellIndexer(CellIndexer):
    def cells(self, lat: float, lng: float) -> tuple[str, str]:
        return (
            h3.latlng_to_cell(lat, lng, RES_COARSE),
            h3.latlng_to_cell(lat, lng, RES_FINE),
        )
