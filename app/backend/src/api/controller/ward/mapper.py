"""Đổi giữa request, DTO của use case và response."""

from api.apigen.models import WardPage
from api.controller.ward.request import ListWardsRequest
from core.application.shared.dto import PageDto
from core.application.ward.dto import ListWardsInputDto, WardListItemDto


def to_list_input(request: ListWardsRequest) -> ListWardsInputDto:
    return ListWardsInputDto(**request.model_dump())


def to_page(page: PageDto[WardListItemDto]) -> WardPage:
    return WardPage.model_validate(page.model_dump())
