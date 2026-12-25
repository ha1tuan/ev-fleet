"""Endpoint đọc danh mục."""

from typing import Annotated

from fastapi import APIRouter, Query

from api.apigen.models import CategoryPage
from api.controller.category.mapper import to_list_input, to_page
from api.controller.category.request import ListCategoriesRequest
from core.application.category.ports_in import CategoryUseCase


def create_category_router(service: CategoryUseCase) -> APIRouter:
    router = APIRouter(prefix="/categories", tags=["categories"])

    @router.get("")
    async def list_categories(request: Annotated[ListCategoriesRequest, Query()]) -> CategoryPage:
        return to_page(await service.get_list(to_list_input(request)))

    return router
