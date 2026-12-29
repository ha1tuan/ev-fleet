"""Tìm đường bằng GraphHopper.

Một request cho mỗi đích: bản mã nguồn mở không có Matrix API.
"""

import asyncio
import logging

import httpx

from core.application.routing.ports_out import RouteEngine
from core.domain.routing.entities import LatLng, Route, VehicleType
from core.domain.routing.errors import (
    PointNotSnappedError,
    PointOutOfBoundsError,
    RouteEngineUnavailableError,
)
from core.domain.shared.errors import DomainError
from core.infrastructure.services.graphhopper.dto import (
    GraphHopperErrorDto,
    GraphHopperPathsDto,
)
from core.infrastructure.services.graphhopper.mapper import PROFILE_BY_VEHICLE, to_route

logger = logging.getLogger(__name__)

MAX_CONCURRENT_ROUTES = 4
"""GraphHopper chỉ một tiến trình với heap 1 GB (`JAVA_OPTS=-Xmx1g`), nên bắn hết một lúc làm
nó chậm đi chứ không nhanh lên."""

TIMEOUT_S = 10.0
"""Chưa đưa ra `.env` vì chưa có số liệu để chọn khác: `took` trên tuyến thử là 201 ms."""

MIN_POINTS = 2
"""Dưới hai điểm thì lớp `line` của bản đồ không vẽ được, coi như không có đường."""

ERROR_BY_DETAIL: dict[str, type[DomainError]] = {
    "com.graphhopper.util.exceptions.PointOutOfBoundsException": PointOutOfBoundsError,
    "com.graphhopper.util.exceptions.PointNotFoundException": PointNotSnappedError,
}

START_INDEX = 0
"""`point_index` của điểm đi trong `hints` của GraphHopper."""


class GraphHopperEngine(RouteEngine):
    def __init__(self, client: httpx.AsyncClient, base_url: str) -> None:
        self._client = client
        self._base_url = base_url.rstrip("/")

    async def find(
        self, start: LatLng, ends: tuple[LatLng, ...], vehicle: VehicleType
    ) -> tuple[Route | DomainError | None, ...]:
        if not ends:
            return ()
        limit = asyncio.Semaphore(MAX_CONCURRENT_ROUTES)

        async def one(end: LatLng) -> Route | DomainError | None:
            async with limit:
                return await self._find_one(start, end, vehicle)

        # return_exceptions mặc định là False: lỗi của điểm đi hoặc của dịch vụ phải lan ra và
        # hủy các nhánh còn lại, vì khi đó không kết quả nào đáng tin.
        return tuple(await asyncio.gather(*(one(end) for end in ends)))

    async def _find_one(
        self, start: LatLng, end: LatLng, vehicle: VehicleType
    ) -> Route | DomainError | None:
        params = [
            ("point", str(start)),
            ("point", str(end)),
            ("profile", PROFILE_BY_VEHICLE[vehicle]),
            ("points_encoded", "false"),
            ("instructions", "false"),
            ("calc_points", "true"),
        ]
        try:
            response = await self._client.get(
                f"{self._base_url}/route", params=params, timeout=TIMEOUT_S
            )
        except httpx.HTTPError as exc:
            logger.warning("GraphHopper %s không phản hồi: %s", self._base_url, exc)
            raise RouteEngineUnavailableError from exc

        if response.status_code == httpx.codes.BAD_REQUEST:
            # Trả về nghĩa là 400 thuộc về đích, không phải điểm đi.
            return self._destination_error(response)
        if response.status_code != httpx.codes.OK:
            logger.warning("GraphHopper trả mã %s", response.status_code)
            raise RouteEngineUnavailableError

        try:
            # ValidationError của Pydantic cũng là ValueError, nên một nhánh bắt đủ cả hai:
            # JSON hỏng, thiếu trường, sai kiểu, và điểm thiếu một trục khi giải nén.
            paths = GraphHopperPathsDto.model_validate_json(response.content).paths
            if not paths or len(paths[0].points.coordinates) < MIN_POINTS:
                return None
            return to_route(paths[0], vehicle)
        except ValueError as exc:
            logger.warning("GraphHopper trả dữ liệu sai dạng: %s", exc)
            raise RouteEngineUnavailableError from exc

    def _destination_error(self, response: httpx.Response) -> DomainError | None:
        """Ném khi 400 thuộc về điểm đi hoặc không hiểu được.

        Thuộc về đích thì trả lý do để tầng gọi nói đúng câu nhắc, hoặc `None` khi không hiểu
        lý do: thà báo không có đường còn hơn bịa ra một câu nhắc sai.
        """
        try:
            hints = GraphHopperErrorDto.model_validate_json(response.content).hints
        except ValueError as exc:
            raise RouteEngineUnavailableError from exc
        hint = hints[0] if hints else None
        if hint is None or hint.details is None:
            logger.warning("GraphHopper trả 400 không nêu lý do")
            raise RouteEngineUnavailableError
        error = ERROR_BY_DETAIL.get(hint.details)
        if hint.point_index is not None and hint.point_index != START_INDEX:
            if error is None:
                logger.warning("GraphHopper trả 400 cho đích với lý do lạ: %s", hint.details)
            return error() if error is not None else None
        if error is None:
            logger.warning("GraphHopper trả 400 với lý do lạ: %s", hint.details)
            raise RouteEngineUnavailableError
        raise error
