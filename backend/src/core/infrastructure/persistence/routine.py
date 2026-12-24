"""Gọi function và procedure trong database, truyền tham số theo tên.

Khóa của `params` là tên trường, thêm tiền tố `p_` thành tên tham số của routine.
"""

from collections.abc import Mapping
from typing import Any

from psycopg import AsyncConnection, sql
from psycopg.rows import dict_row


def _call(prefix: str, name: str, params: Mapping[str, object]) -> sql.Composed:
    args = sql.SQL(", ").join(
        sql.SQL("{} => {}").format(sql.Identifier(f"p_{key}"), sql.Placeholder(key))
        for key in params
    )
    return sql.SQL(prefix + " {}({})").format(sql.Identifier(name), args)


async def call_function(
    conn: AsyncConnection[Any], name: str, params: Mapping[str, object]
) -> list[dict[str, Any]]:
    async with conn.cursor(row_factory=dict_row) as cursor:
        await cursor.execute(_call("SELECT * FROM", name, params), params)
        return await cursor.fetchall()


async def call_procedure(
    conn: AsyncConnection[Any], name: str, params: Mapping[str, object]
) -> dict[str, Any]:
    """Trả về các tham số INOUT của procedure."""
    async with conn.cursor(row_factory=dict_row) as cursor:
        await cursor.execute(_call("CALL", name, params), params)
        return await cursor.fetchone() or {}
