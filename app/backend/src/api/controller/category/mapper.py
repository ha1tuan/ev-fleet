"""Đổi giữa request, DTO của use case và response."""

from api.apigen.models import CategoryPage
from api.controller.category.request import ListCategoriesRequest
from core.application.category.dto import CategoryListItemDto, ListCategoriesInputDto
from core.application.shared.dto import PageDto


def to_list_input(request: ListCategoriesRequest) -> ListCategoriesInputDto:
    return ListCategoriesInputDto(**request.model_dump())


def to_page(page: PageDto[CategoryListItemDto]) -> CategoryPage:
    return CategoryPage.model_validate(page.model_dump())
