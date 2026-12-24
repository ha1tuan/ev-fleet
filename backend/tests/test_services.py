from uuid import uuid4

import pytest
from support.fakes import FakeCache, FakeTransactor, FakeWidgetRepository
from support.widget import (
    CachedWidgetService,
    CreateWidgetInputDto,
    ListWidgetsInputDto,
    UpdateWidgetInputDto,
    WidgetLockedError,
    WidgetNotFoundError,
    WidgetService,
)

from core.application.shared.dto import IdDto


class Setup:
    def __init__(self, service: type[WidgetService] = CachedWidgetService) -> None:
        self.log: list[str] = []
        self.repo = FakeWidgetRepository(self.log)
        self.tx = FakeTransactor(self.log)
        self.cache = FakeCache(self.log)
        self.service = service(self.repo, self.tx, self.cache)


FIRST_PAGE = ListWidgetsInputDto(page=1, page_size=20)
UPDATE = UpdateWidgetInputDto(name="b", status="offline")


async def test_write_returns_only_id() -> None:
    s = Setup()
    created = await s.service.create(CreateWidgetInputDto(name="a"))
    assert type(created) is IdDto
    assert list(s.repo.rows) == [created.id]
    assert await s.service.update(created.id, UPDATE) == created
    assert s.repo.rows[created.id].name == "b"
    assert await s.service.delete(created.id) == created
    assert s.repo.rows == {}


async def test_not_found_is_passed_through() -> None:
    s = Setup()
    for call in (
        s.service.get_detail(uuid4()),
        s.service.update(uuid4(), UPDATE),
        s.service.delete(uuid4()),
    ):
        with pytest.raises(WidgetNotFoundError):
            await call
    assert not any(entry.startswith("invalidate") for entry in s.log)


async def test_failed_validation_writes_nothing() -> None:
    s = Setup()
    with pytest.raises(WidgetLockedError):
        await s.service.create(CreateWidgetInputDto(name="locked"))
    assert s.log == []


async def test_cache_off_by_default() -> None:
    s = Setup(WidgetService)
    await s.service.get_list(FIRST_PAGE)
    await s.service.get_list(FIRST_PAGE)
    await s.service.create(CreateWidgetInputDto(name="a"))
    assert s.log == ["get_list", "get_list", "create", "commit"]
    assert s.cache.ttls == []


async def test_second_read_uses_cache() -> None:
    s = Setup()
    id = (await s.service.create(CreateWidgetInputDto(name="a"))).id
    s.log.clear()
    assert await s.service.get_list(FIRST_PAGE) == await s.service.get_list(FIRST_PAGE)
    await s.service.get_list(ListWidgetsInputDto(page=2, page_size=20))
    assert await s.service.get_detail(id) == await s.service.get_detail(id)
    assert s.log == ["get_list", "get_list", "get_detail"]
    assert set(s.cache.ttls) == {60}


async def test_write_invalidates_after_commit() -> None:
    s = Setup()
    await s.service.create(CreateWidgetInputDto(name="a"))
    assert s.log == ["create", "commit", "invalidate widget scorecard"]


async def test_service_without_cache_can_refresh_other_modules() -> None:
    class Service(WidgetService):
        cache_also_invalidates = ("scorecard",)

    s = Setup(Service)
    await s.service.create(CreateWidgetInputDto(name="a"))
    assert s.log == ["create", "commit", "invalidate scorecard"]


async def test_read_inside_transaction_skips_cache() -> None:
    s = Setup()
    async with s.tx.in_tx():
        await s.service.get_list(FIRST_PAGE)
    assert s.cache.values == {}


def test_ttl_without_namespace_is_rejected() -> None:
    with pytest.raises(TypeError, match="cache_namespace"):

        class _Bad(WidgetService):
            cache_ttl_s = 60


def test_ttl_must_be_positive() -> None:
    with pytest.raises(TypeError, match="cache_ttl_s"):

        class _Bad(WidgetService):
            cache_namespace = "widget"
            cache_ttl_s = 0
