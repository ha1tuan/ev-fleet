"""Lớp cha cho repository, chỉ gọi routine trong database.

Với `routine_prefix = "station"`, các routine phải có là `station_list`, `station_get`
và, nếu có phần ghi, `station_create`, `station_update`, `station_delete`.
"""

from collections.abc import Mapping
from typing import ClassVar
from uuid import UUID

from psycopg import IntegrityError
from pydantic import BaseModel

from core.application.shared.dto import PageDto, PageQueryDto
from core.application.shared.ports_out import CrudRepository, ReadRepository
from core.domain.shared.errors import DomainError, NotFoundError
from core.infrastructure.persistence.routine import call_function, call_procedure
from core.infrastructure.persistence.transactor import PgTransactor


def routine_fields(dto: BaseModel) -> dict[str, object]:
    return {name: getattr(dto, name) for name in type(dto).model_fields}


class BaseReadRepository[Q: PageQueryDto, I: BaseModel, D: BaseModel](ReadRepository[Q, I, D]):
    routine_prefix: ClassVar[str]
    not_found: ClassVar[type[NotFoundError]]

    def __init__(self, db: PgTransactor) -> None:
        self._db = db

    async def get_list(self, query: Q) -> PageDto[I]:
        async with self._db.connection() as conn:
            [row] = await call_function(conn, f"{self.routine_prefix}_list", routine_fields(query))
        return PageDto[self.item_model](
            items=row["items"], page=query.page, page_size=query.page_size, total=row["total"]
        )

    async def get_detail(self, id: UUID) -> D:
        async with self._db.connection() as conn:
            rows = await call_function(conn, f"{self.routine_prefix}_get", {"id": id})
        if not rows:
            raise self.not_found
        return self.detail_model.model_validate(rows[0])


class BaseCrudRepository[Q: PageQueryDto, I: BaseModel, D: BaseModel, C: BaseModel, U: BaseModel](
    BaseReadRepository[Q, I, D], CrudRepository[Q, I, D, C, U]
):
    # Tên ràng buộc trong database -> lỗi nghiệp vụ. Không khai báo thì thành lỗi 500.
    constraint_errors: ClassVar[Mapping[str, type[DomainError]]] = {}

    async def create(self, dto: C) -> UUID:
        id = await self._write("create", {**routine_fields(dto), "id": None})
        if id is None:
            raise RuntimeError(f"{self.routine_prefix}_create không trả về p_id")
        return id

    async def update(self, id: UUID, dto: U) -> UUID:
        return self._found(await self._write("update", {**routine_fields(dto), "id": id}))

    async def delete(self, id: UUID) -> UUID:
        return self._found(await self._write("delete", {"id": id}))

    async def _write(self, action: str, params: Mapping[str, object]) -> UUID | None:
        try:
            async with self._db.connection() as conn:
                row = await call_procedure(conn, f"{self.routine_prefix}_{action}", params)
        except IntegrityError as exc:
            error = self.constraint_errors.get(exc.diag.constraint_name or "")
            if error is None:
                raise
            raise error from exc
        return row["p_id"]

    def _found(self, id: UUID | None) -> UUID:
        if id is None:
            raise self.not_found
        return id
