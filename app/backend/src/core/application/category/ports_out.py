"""Interface của danh mục, `infrastructure` hiện thực."""

from core.application.category.dto import (
    CategoryDetailDto,
    CategoryListItemDto,
    ListCategoriesInputDto,
)
from core.application.shared.ports_out import ReadRepository


class CategoryRepository(
    ReadRepository[ListCategoriesInputDto, CategoryListItemDto, CategoryDetailDto]
): ...
