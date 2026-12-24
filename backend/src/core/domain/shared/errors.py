"""Lỗi nghiệp vụ gốc. Module kế thừa và đặt `code`, `message` riêng."""

from typing import ClassVar


class DomainError(Exception):
    code: ClassVar[str] = "DOMAIN_ERROR"
    message: str = "Không thực hiện được yêu cầu."

    def __init__(self, message: str | None = None) -> None:
        if message is not None:
            self.message = message
        super().__init__(self.message)


class NotFoundError(DomainError):
    code = "NOT_FOUND"
    message = "Không tìm thấy dữ liệu."


class ConflictError(DomainError):
    code = "CONFLICT"
    message = "Dữ liệu bị trùng hoặc đang được dùng."
