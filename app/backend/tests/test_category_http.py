"""Endpoint danh mục, chạy với repository giả."""

from collections.abc import Iterator
from uuid import UUID, uuid4

import httpx
import pytest
from fastapi import FastAPI
from support.contract import assert_request_matches_contract
from support.fakes import FakeCache, FakeTransactor
from test_http import check_error

from api.controller.category.request import ListCategoriesRequest
from api.controller.category.router import create_category_router
from api.middleware.request_id import RequestIdMiddleware
from api.response.errors import register_error_handlers
from core.application.category.dto import (
    CategoryDetailDto,
    CategoryListItemDto,
    ListCategoriesInputDto,
)
from core.application.category.ports_out import CategoryRepository
from core.application.category.service import CategoryServiceImpl
from core.application.shared.dto import PageDto
from core.domain.category.errors import CategoryNotFoundError

SWAP = CategoryListItemDto(
    id=UUID(int=1),
    group_code="station_category",
    code="swap",
    name="Điểm đổi pin",
    description=None,
    sort_order=1,
    is_active=True,
)


class FakeCategoryRepository(CategoryRepository):
    item_model = CategoryListItemDto
    detail_model = CategoryDetailDto

    def __init__(self) -> None:
        self.queries: list[ListCategoriesInputDto] = []

    async def get_list(self, query: ListCategoriesInputDto) -> PageDto[CategoryListItemDto]:
        self.queries.append(query)
        return PageDto[CategoryListItemDto](
            items=[SWAP], page=query.page, page_size=query.page_size, total=1
        )

    async def get_detail(self, id: UUID) -> CategoryDetailDto:
        raise CategoryNotFoundError


@pytest.fixture
def repo() -> FakeCategoryRepository:
    return FakeCategoryRepository()


@pytest.fixture
def client(repo: FakeCategoryRepository) -> Iterator[httpx.AsyncClient]:
    log: list[str] = []
    tx = FakeTransactor(log)
    app = FastAPI()
    app.include_router(create_category_router(CategoryServiceImpl(repo, tx, FakeCache(log))))
    app.add_middleware(RequestIdMiddleware)
    register_error_handlers(app, {})
    transport = httpx.ASGITransport(app=app)
    yield httpx.AsyncClient(transport=transport, base_url="http://test")


async def test_list_returns_page(client: httpx.AsyncClient) -> None:
    response = await client.get("/categories?group=station_category")
    assert response.status_code == 200
    body = response.json()
    assert body["total"] == 1
    assert body["items"][0] == {
        "id": str(UUID(int=1)),
        "group_code": "station_category",
        "code": "swap",
        "name": "Điểm đổi pin",
        "description": None,
        "sort_order": 1,
        "is_active": True,
    }


async def test_list_passes_filters(client: httpx.AsyncClient, repo: FakeCategoryRepository) -> None:
    params = {"page": 2, "page_size": 5, "search": " pin ", "sort_by": "name", "sort_dir": "desc"}
    assert (await client.get("/categories", params=params)).status_code == 200
    assert repo.queries[0].model_dump() == params | {"search": "pin", "group": None}


async def test_defaults_sort_by_sort_order_asc(
    client: httpx.AsyncClient, repo: FakeCategoryRepository
) -> None:
    assert (await client.get("/categories")).status_code == 200
    assert (repo.queries[0].sort_by, repo.queries[0].sort_dir) == ("sort_order", "asc")


@pytest.mark.parametrize(
    "query",
    ["sort_by=xoa", "page_size=101", "page=0", f"group={'a' * 51}", "mau=1"],
)
async def test_bad_request_is_rejected(client: httpx.AsyncClient, query: str) -> None:
    check_error(await client.get(f"/categories?{query}"), 400, "INVALID_REQUEST")


async def test_detail_not_found_is_404(repo: FakeCategoryRepository) -> None:
    log: list[str] = []
    service = CategoryServiceImpl(repo, FakeTransactor(log), FakeCache(log))
    with pytest.raises(CategoryNotFoundError):
        await service.get_detail(uuid4())


def test_request_matches_contract() -> None:
    assert_request_matches_contract("/categories", ListCategoriesRequest)
