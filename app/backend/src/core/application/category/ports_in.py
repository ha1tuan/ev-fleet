"""Interface use case của danh mục, `api` gọi vào."""

from core.application.category.dto import (
    CategoryDetailDto,
    CategoryListItemDto,
    ListCategoriesInputDto,
)
from core.application.shared.ports_in import ReadUseCase


class CategoryUseCase(
    ReadUseCase[ListCategoriesInputDto, CategoryListItemDto, CategoryDetailDto]
): ...
