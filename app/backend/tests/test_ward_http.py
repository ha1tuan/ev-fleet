"""Endpoint xã, phường, chạy với repository giả."""

from collections.abc import Iterator
from uuid import UUID, uuid4

import httpx
import pytest
from fastapi import FastAPI
from support.contract import assert_request_matches_contract
from support.fakes import FakeCache, FakeTransactor
from test_http import check_error

from api.controller.ward.request import ListWardsRequest
from api.controller.ward.router import create_ward_router
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.shared.dto import PageDto
from core.application.ward.dto import ListWardsInputDto, WardListItemDto
from core.application.ward.ports_out import WardRepository
from core.application.ward.service import WardServiceImpl
from core.domain.ward.errors import WardNotFoundError

BA_DINH = WardListItemDto(id=UUID(int=1), name="Phường Ba Đình")


class FakeWardRepository(WardRepository):
    item_model = WardListItemDto
    detail_model = WardListItemDto

    def __init__(self) -> None:
        self.queries: list[ListWardsInputDto] = []

    async def get_list(self, query: ListWardsInputDto) -> PageDto[WardListItemDto]:
        self.queries.append(query)
        return PageDto[WardListItemDto](
            items=[BA_DINH], page=query.page, page_size=query.page_size, total=1
        )

    async def get_detail(self, id: UUID) -> WardListItemDto:
        raise WardNotFoundError


@pytest.fixture
def repo() -> FakeWardRepository:
    return FakeWardRepository()


@pytest.fixture
def client(repo: FakeWardRepository) -> Iterator[httpx.AsyncClient]:
    log: list[str] = []
    app = FastAPI()
    app.include_router(
        create_ward_router(WardServiceImpl(repo, FakeTransactor(log), FakeCache(log)))
    )
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, {})
    yield httpx.AsyncClient(transport=httpx.ASGITransport(app=app), base_url="http://test")


async def test_list_wards_returns_page(client: httpx.AsyncClient) -> None:
    response = await client.get("/wards")
    assert response.status_code == 200
    body = response.json()
    assert body["total"] == 1
    assert body["items"][0] == {"id": str(UUID(int=1)), "name": "Phường Ba Đình"}


async def test_defaults_sort_by_name_asc(
    client: httpx.AsyncClient, repo: FakeWardRepository
) -> None:
    assert (await client.get("/wards")).status_code == 200
    assert (repo.queries[0].sort_by, repo.queries[0].sort_dir) == ("name", "asc")


async def test_page_size_over_limit_is_rejected(client: httpx.AsyncClient) -> None:
    # Vượt 100 phải là 400, không được cắt ngầm về 100 rồi trả 200.
    check_error(await client.get("/wards?page_size=101"), 400, "INVALID_REQUEST")


@pytest.mark.parametrize("query", ["sort_by=xoa", "page=0", f"search={'a' * 101}", "mau=1"])
async def test_bad_request_is_rejected(client: httpx.AsyncClient, query: str) -> None:
    check_error(await client.get(f"/wards?{query}"), 400, "INVALID_REQUEST")


async def test_detail_not_found_is_404(repo: FakeWardRepository) -> None:
    log: list[str] = []
    service = WardServiceImpl(repo, FakeTransactor(log), FakeCache(log))
    with pytest.raises(WardNotFoundError):
        await service.get_detail(uuid4())


def test_request_matches_contract() -> None:
    assert_request_matches_contract("/wards", ListWardsRequest)
