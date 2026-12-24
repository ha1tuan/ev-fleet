import logging
from collections.abc import Iterator
from typing import Any
from uuid import UUID, uuid4

import httpx
import pytest
from support.fakes import FakeCache, FakeTransactor, FakeWidgetRepository
from support.widget import CachedWidgetService, ListWidgetsInputDto, WidgetNameTakenError
from support.widget_api import create_app

from api.middleware.request_id import RequestIdFilter
from core.domain.shared.errors import DomainError


@pytest.fixture
def repo() -> FakeWidgetRepository:
    return FakeWidgetRepository([])


@pytest.fixture
def client(repo: FakeWidgetRepository, runner: Any) -> Iterator[httpx.AsyncClient]:
    app = create_app(CachedWidgetService(repo, FakeTransactor([]), FakeCache([])))
    transport = httpx.ASGITransport(app, raise_app_exceptions=False)
    client = httpx.AsyncClient(transport=transport, base_url="http://test")
    yield client
    runner.run(client.aclose())


def check_error(response: httpx.Response, status: int, code: str) -> str:
    """Kiểm tra dạng lỗi, trả về message."""
    assert response.status_code == status, response.text
    body = response.json()
    assert body.keys() == {"error"}
    assert body["error"].keys() == {"code", "message", "request_id"}
    assert body["error"]["code"] == code
    assert body["error"]["request_id"] == response.headers["X-Request-ID"]
    UUID(body["error"]["request_id"])
    return body["error"]["message"]


async def test_success_shapes(client: httpx.AsyncClient) -> None:
    created = await client.post("/widgets", json={"name": "a", "note": "n"})
    id = created.json()["id"]
    assert (created.status_code, created.json()) == (201, {"id": id})
    UUID(created.headers["X-Request-ID"])

    listed = await client.get("/widgets")
    assert listed.status_code == 200
    body = listed.json()
    assert {k: v for k, v in body.items() if k != "items"} == {
        "page": 1,
        "page_size": 20,
        "total": 1,
    }
    assert [item.keys() for item in body["items"]] == [{"id", "name", "created_at"}]

    detail = await client.get(f"/widgets/{id}")
    assert detail.status_code == 200
    assert detail.json().keys() == {"id", "name", "status", "note", "created_at"}

    updated = await client.put(f"/widgets/{id}", json={"name": "b", "status": "offline"})
    assert (updated.status_code, updated.json()) == (200, {"id": id})
    deleted = await client.delete(f"/widgets/{id}")
    assert (deleted.status_code, deleted.json()) == (200, {"id": id})


async def test_page_beyond_data(client: httpx.AsyncClient) -> None:
    await client.post("/widgets", json={"name": "a"})
    body = (await client.get("/widgets", params={"page": 9})).json()
    assert (body["items"], body["total"]) == ([], 1)


@pytest.mark.parametrize(
    ("query", "field"),
    [
        ("page_size=101", "page_size"),
        ("page_size=0", "page_size"),
        ("page=0", "page"),
        ("page=1000001", "page"),
        ("page=abc", "page"),
        ("sort_by=password", "sort_by"),
        ("sort_dir=up", "sort_dir"),
        ("unknown=1", "unknown"),
        ("search=" + "a" * 101, "search"),
        ("search=a%00b", ""),
    ],
)
async def test_invalid_query(client: httpx.AsyncClient, query: str, field: str) -> None:
    message = check_error(await client.get(f"/widgets?{query}"), 400, "INVALID_REQUEST")
    assert field in message


@pytest.mark.parametrize(
    "content",
    [
        '{"name": ""}',
        '{"name": "a", "id": "x"}',
        '{"name": "a\\u0000b"}',
        '{"name": "a", "note": "\\u0000"}',
        '{"name": ',
        "[]",
        "",
    ],
)
async def test_invalid_body(client: httpx.AsyncClient, content: str) -> None:
    headers = {"Content-Type": "application/json"}
    response = await client.post("/widgets", content=content, headers=headers)
    check_error(response, 400, "INVALID_REQUEST")


async def test_broken_json_names_no_field(client: httpx.AsyncClient) -> None:
    headers = {"Content-Type": "application/json"}
    response = await client.post("/widgets", content='{"name": ', headers=headers)
    assert response.json()["error"]["message"] == "Dữ liệu gửi lên không hợp lệ."


@pytest.mark.parametrize(("search", "expected"), [("", None), ("  ", None), (" a ", "a")])
async def test_blank_search_means_no_search(
    client: httpx.AsyncClient,
    repo: FakeWidgetRepository,
    monkeypatch: pytest.MonkeyPatch,
    search: str,
    expected: str | None,
) -> None:
    seen: list[str | None] = []
    original = repo.get_list

    async def spy(query: ListWidgetsInputDto) -> Any:
        seen.append(query.search)
        return await original(query)

    monkeypatch.setattr(repo, "get_list", spy)
    response = await client.get("/widgets", params={"search": search})
    assert (response.status_code, seen) == (200, [expected])


async def test_domain_errors(
    client: httpx.AsyncClient, repo: FakeWidgetRepository, monkeypatch: pytest.MonkeyPatch
) -> None:
    check_error(await client.get("/widgets/not-a-uuid"), 400, "INVALID_REQUEST")
    message = check_error(await client.get(f"/widgets/{uuid4()}"), 404, "WIDGET_NOT_FOUND")
    assert message == "Không tìm thấy widget."
    check_error(await client.post("/widgets", json={"name": "locked"}), 423, "WIDGET_LOCKED")

    async def taken(dto: object) -> UUID:
        raise WidgetNameTakenError

    monkeypatch.setattr(repo, "create", taken)
    check_error(await client.post("/widgets", json={"name": "a"}), 409, "WIDGET_NAME_TAKEN")


async def test_unknown_path_and_method(client: httpx.AsyncClient) -> None:
    check_error(await client.get("/nowhere"), 404, "NOT_FOUND")
    response = await client.patch("/widgets")
    check_error(response, 405, "METHOD_NOT_ALLOWED")
    assert "allow" in response.headers


@pytest.mark.parametrize("error", [RuntimeError("mật khẩu=123"), DomainError("mật khẩu=123")])
async def test_undeclared_error_hides_details(
    client: httpx.AsyncClient,
    repo: FakeWidgetRepository,
    monkeypatch: pytest.MonkeyPatch,
    caplog: pytest.LogCaptureFixture,
    error: Exception,
) -> None:
    async def fail(id: UUID) -> None:
        raise error

    monkeypatch.setattr(repo, "get_detail", fail)
    response = await client.get(f"/widgets/{uuid4()}")
    check_error(response, 500, "INTERNAL")
    assert "123" not in response.text
    [record] = [r for r in caplog.records if r.name == "api.response.errors"]
    assert record.exc_info
    assert record.request_id == response.headers["X-Request-ID"]


async def test_log_filter_adds_request_id(
    client: httpx.AsyncClient, repo: FakeWidgetRepository, monkeypatch: pytest.MonkeyPatch
) -> None:
    records: list[logging.LogRecord] = []

    async def log_and_find(query: ListWidgetsInputDto) -> Any:
        record = logging.makeLogRecord({"msg": "x"})
        assert RequestIdFilter().filter(record)
        records.append(record)
        return await FakeWidgetRepository([]).get_list(query)

    monkeypatch.setattr(repo, "get_list", log_and_find)
    response = await client.get("/widgets")
    assert records[0].request_id == response.headers["X-Request-ID"]
    outside = logging.makeLogRecord({"msg": "x"})
    RequestIdFilter().filter(outside)
    assert outside.request_id == "-"
