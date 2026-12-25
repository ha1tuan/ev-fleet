"""Đọc danh mục."""

from core.application.category.dto import (
    CategoryDetailDto,
    CategoryListItemDto,
    ListCategoriesInputDto,
)
from core.application.category.ports_in import CategoryUseCase
from core.application.shared.services import BaseReadService


class CategoryServiceImpl(
    BaseReadService[ListCategoriesInputDto, CategoryListItemDto, CategoryDetailDto],
    CategoryUseCase,
):
    """Danh mục gần như không đổi nên cache được lâu."""

    cache_namespace = "category"
    cache_ttl_s = 600
