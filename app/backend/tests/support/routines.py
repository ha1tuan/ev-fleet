"""So routine trong database với DTO. Module nào dùng lớp cha cũng phải có test gọi hàm này."""

from itertools import product
from typing import Any, get_args

from psycopg import AsyncConnection
from pydantic import BaseModel

from core.application.shared.dto import PageQueryDto

IN_MODES = {"i", "b", "v"}  # IN, INOUT, VARIADIC


async def _signature(conn: AsyncConnection[Any], name: str) -> tuple[str, set[str], set[str]]:
    cursor = await conn.execute(
        "SELECT prokind::text, proargnames, proargmodes::text[] FROM pg_proc "
        "WHERE proname = %s AND pg_function_is_visible(oid)",
        [name],
    )
    rows = await cursor.fetchall()
    assert len(rows) == 1, f"{name}: cần đúng 1 routine, đang có {len(rows)}"
    kind, names, modes = rows[0]
    names = names or []
    modes = modes or ["i"] * len(names)
    pairs = list(zip(names, modes, strict=True))
    return kind, {n for n, m in pairs if m in IN_MODES}, {n for n, m in pairs if m == "t"}


def _params(model: type[BaseModel]) -> set[str]:
    return {f"p_{field}" for field in model.model_fields}


async def assert_routines_match(
    conn: AsyncConnection[Any],
    prefix: str,
    *,
    query: type[PageQueryDto],
    detail: type[BaseModel],
    create: type[BaseModel] | None = None,
    update: type[BaseModel] | None = None,
    delete_extra: frozenset[str] = frozenset(),
) -> None:
    """`delete_extra` là tham số ngoài `p_id` của delete, ví dụ người xóa khi xóa mềm."""
    kind, params, _ = await _signature(conn, f"{prefix}_list")
    assert (kind, params) == ("f", _params(query)), f"{prefix}_list không khớp {query.__name__}"

    kind, params, columns = await _signature(conn, f"{prefix}_get")
    assert (kind, params) == ("f", {"p_id"}), f"{prefix}_get phải là function nhận p_id"
    assert columns == set(detail.model_fields), f"{prefix}_get không khớp {detail.__name__}"

    for action, model in (("create", create), ("update", update)):
        if model is not None:
            kind, params, _ = await _signature(conn, f"{prefix}_{action}")
            assert (kind, params) == ("p", _params(model) | {"p_id"}), (
                f"{prefix}_{action} không khớp {model.__name__}"
            )
    if create or update:
        kind, params, _ = await _signature(conn, f"{prefix}_delete")
        assert (kind, params) == ("p", {"p_id"} | delete_extra), (
            f"{prefix}_delete phải là procedure nhận p_id{''.join(f', {p}' for p in delete_extra)}"
        )

    columns_allowed = get_args(query.model_fields["sort_by"].annotation)
    assert columns_allowed, f"{query.__name__}.sort_by phải là Literal"
    for sort_by, sort_dir in product(columns_allowed, ("asc", "desc")):
        await conn.execute(
            f"SELECT * FROM {prefix}_list("
            "p_page => 1, p_page_size => 1, p_sort_by => %s, p_sort_dir => %s)",
            [sort_by, sort_dir],
        )
