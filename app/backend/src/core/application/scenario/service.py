"""Thêm, sửa, xóa kịch bản và sự kiện của kịch bản."""

from uuid import UUID

from core.application.scenario.dto import (
    CreateScenarioEventInputDto,
    CreateScenarioInputDto,
    ListScenarioEventsInputDto,
    ListScenariosInputDto,
    ScenarioDetailDto,
    ScenarioEventDetailDto,
    ScenarioEventListItemDto,
    ScenarioListItemDto,
    UpdateScenarioEventInputDto,
    UpdateScenarioInputDto,
)
from core.application.scenario.ports_in import ScenarioEventUseCase, ScenarioUseCase
from core.application.scenario.ports_out import ScenarioRepository
from core.application.shared.dto import IdDto
from core.application.shared.ports_out import Cache, Transactor
from core.application.shared.services import BaseCrudService
from core.domain.scenario.event import check_event_target, check_event_time


class ScenarioServiceImpl(
    BaseCrudService[
        ListScenariosInputDto,
        ScenarioListItemDto,
        ScenarioDetailDto,
        CreateScenarioInputDto,
        UpdateScenarioInputDto,
    ],
    ScenarioUseCase,
):
    """Luật của kịch bản nằm ở request (định dạng) và database (mã danh mục, trùng mã)."""

    cache_namespace = "scenario"
    cache_ttl_s = 60
    # Xóa kịch bản kéo theo mọi sự kiện của nó (on delete cascade), nên danh sách sự kiện
    # đã lưu cũng cũ theo. Không khai ở đây thì sự kiện của kịch bản đã xóa còn hiện 60 giây.
    cache_also_invalidates = ("scenario_event",)

    def __init__(self, repo: ScenarioRepository, tx: Transactor, cache: Cache) -> None:
        super().__init__(repo, tx, cache)
        self._scenario_repo = repo

    async def set_active(self, id: UUID, is_active: bool) -> IdDto:
        async with self._tx.in_tx():
            changed = await self._scenario_repo.set_active(id, is_active)
            # Tự viết phần ghi thì lớp cha không làm mới cache hộ.
            self._refresh_cache_on_commit()
        return IdDto(id=changed)


class ScenarioEventServiceImpl(
    BaseCrudService[
        ListScenarioEventsInputDto,
        ScenarioEventListItemDto,
        ScenarioEventDetailDto,
        CreateScenarioEventInputDto,
        UpdateScenarioEventInputDto,
    ],
    ScenarioEventUseCase,
):
    """Danh sách kịch bản hiện số sự kiện nên ghi sự kiện phải xóa luôn cache kịch bản."""

    cache_namespace = "scenario_event"
    cache_ttl_s = 60
    cache_also_invalidates = ("scenario",)

    async def validate_create(self, dto: CreateScenarioEventInputDto) -> None:
        self._check(dto)

    async def validate_update(self, id: UUID, dto: UpdateScenarioEventInputDto) -> None:
        self._check(dto)

    @staticmethod
    def _check(dto: CreateScenarioEventInputDto | UpdateScenarioEventInputDto) -> None:
        check_event_time(dto.starts_at, dto.ends_at)
        check_event_target(dto.event_type_code, station_id=dto.station_id, magnitude=dto.magnitude)
