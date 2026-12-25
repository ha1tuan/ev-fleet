"""Đổi giữa request, DTO của use case và response."""

from decimal import Decimal

from api.apigen.models import IdResponse, StationDetail, StationPage
from api.controller.station.request import (
    CreateStationRequest,
    ListStationsRequest,
    UpdateStationRequest,
)
from core.application.shared.dto import IdDto, PageDto
from core.application.station.dto import (
    CreateStationInputDto,
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
    UpdateStationInputDto,
)

# Service tính lại ô H3 từ lat, lng nên chỗ này điền tạm chuỗi rỗng.
PENDING_CELL = ""


def to_list_input(request: ListStationsRequest) -> ListStationsInputDto:
    return ListStationsInputDto(**request.model_dump())


def to_create_input(request: CreateStationRequest) -> CreateStationInputDto:
    fields = request.model_dump()
    power_kw = fields.pop("power_kw")
    return CreateStationInputDto(
        **fields,
        # numeric của PostgreSQL không nhận float, phải qua Decimal.
        power_kw=None if power_kw is None else Decimal(str(power_kw)),
        h3_res8=PENDING_CELL,
        h3_res9=PENDING_CELL,
    )


def to_update_input(request: UpdateStationRequest) -> UpdateStationInputDto:
    return UpdateStationInputDto(**request.model_dump(), h3_res8=PENDING_CELL, h3_res9=PENDING_CELL)


def to_id(dto: IdDto) -> IdResponse:
    return IdResponse(id=dto.id)


def to_page(page: PageDto[StationListItemDto]) -> StationPage:
    return StationPage.model_validate(page.model_dump())


def to_detail(station: StationDetailDto) -> StationDetail:
    return StationDetail.model_validate(station.model_dump())
