"""Đổi mọi lỗi sang `{"error": {"code", "message", "request_id"}}`."""

import logging
from collections.abc import Mapping
from http import HTTPStatus

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from starlette.exceptions import HTTPException

from api.apigen.models import ErrorDetail, ErrorResponse
from api.middleware.request_id import HEADER
from core.domain.shared.errors import ConflictError, DomainError, NotFoundError

logger = logging.getLogger(__name__)

BASE_STATUS: dict[type[DomainError], int] = {NotFoundError: 404, ConflictError: 409}


def _respond(
    request: Request, status: int, code: str, message: str, headers: Mapping[str, str] | None = None
) -> JSONResponse:
    request_id = request.state.request_id
    body = ErrorResponse(error=ErrorDetail(code=code, message=message, request_id=request_id))
    return JSONResponse(
        body.model_dump(mode="json"), status, headers={**(headers or {}), HEADER: request_id}
    )


def _internal(request: Request, exc: Exception) -> JSONResponse:
    logger.error(
        "lỗi không khai báo ở %s %s",
        request.method,
        request.url.path,
        exc_info=exc,
        extra={"request_id": request.state.request_id},
    )
    return _respond(request, 500, "INTERNAL", "Hệ thống gặp lỗi, vui lòng thử lại sau.")


async def _on_unexpected(request: Request, exc: Exception) -> JSONResponse:
    return _internal(request, exc)


async def _on_invalid_request(request: Request, exc: RequestValidationError) -> JSONResponse:
    # Chỉ nêu tên trường. Giá trị client gửi có thể là dữ liệu nhạy cảm.
    fields = dict.fromkeys(
        ".".join(str(part) for part in error["loc"][1:])
        for error in exc.errors()
        if error["type"] != "json_invalid"  # loc là vị trí ký tự, không phải tên trường
    )
    names = ", ".join(name for name in fields if name)
    message = "Dữ liệu gửi lên không hợp lệ" + (f": {names}." if names else ".")
    return _respond(request, 400, "INVALID_REQUEST", message)


async def _on_http_exception(request: Request, exc: HTTPException) -> JSONResponse:
    code = HTTPStatus(exc.status_code).name
    return _respond(request, exc.status_code, code, str(exc.detail), exc.headers)


def register_error_handlers(
    app: FastAPI, status_by_error: Mapping[type[DomainError], int] | None = None
) -> None:
    """`status_by_error` gộp từ `controller/<module>/errors.py`.

    Lỗi kế thừa `NotFoundError` là 404, `ConflictError` là 409, không cần khai báo.
    Cần có `RequestIdMiddleware` trong cùng app.
    """
    statuses = BASE_STATUS | dict(status_by_error or {})

    async def on_domain_error(request: Request, exc: DomainError) -> JSONResponse:
        status = next((statuses[c] for c in type(exc).__mro__ if c in statuses), None)
        if status is None:
            return _internal(request, exc)
        return _respond(request, status, exc.code, exc.message)

    app.add_exception_handler(DomainError, on_domain_error)
    app.add_exception_handler(RequestValidationError, _on_invalid_request)
    app.add_exception_handler(HTTPException, _on_http_exception)
    app.add_exception_handler(Exception, _on_unexpected)
