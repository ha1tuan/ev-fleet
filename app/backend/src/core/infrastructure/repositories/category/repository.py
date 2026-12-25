"""Đọc danh mục qua các function `category_*`."""

from core.application.category.dto import (
    CategoryDetailDto,
    CategoryListItemDto,
    ListCategoriesInputDto,
)
from core.application.category.ports_out import CategoryRepository
from core.domain.category.errors import CategoryNotFoundError
from core.infrastructure.persistence.base_repository import BaseReadRepository


class CategoryRepositoryImpl(
    BaseReadRepository[ListCategoriesInputDto, CategoryListItemDto, CategoryDetailDto],
    CategoryRepository,
):
    routine_prefix = "category"
    item_model = CategoryListItemDto
    detail_model = CategoryDetailDto
    not_found = CategoryNotFoundError
