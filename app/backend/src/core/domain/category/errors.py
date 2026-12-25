"""Lỗi nghiệp vụ của danh mục."""

from core.domain.shared.errors import NotFoundError


class CategoryNotFoundError(NotFoundError):
    code = "CATEGORY_NOT_FOUND"
    message = "Không tìm thấy mục danh mục."
