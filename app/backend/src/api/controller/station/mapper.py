"""Đổi giữa request, DTO của use case và response."""

from api.apigen.models import StationDetail, StationPage
from api.controller.station.request import ListStationsRequest
from core.application.shared.dto import PageDto
from core.application.station.dto import (
    ListStationsInputDto,
    StationDetailDto,
    StationListItemDto,
)


def to_list_input(request: ListStationsRequest) -> ListStationsInputDto:
    return ListStationsInputDto(**request.model_dump())


def to_page(page: PageDto[StationListItemDto]) -> StationPage:
    return StationPage.model_validate(page.model_dump())


def to_detail(station: StationDetailDto) -> StationDetail:
    return StationDetail.model_validate(station.model_dump())
