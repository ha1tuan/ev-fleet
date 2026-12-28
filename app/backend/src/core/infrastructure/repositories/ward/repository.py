"""Đọc xã, phường qua function `ward_list`."""

from uuid import UUID

from core.application.ward.dto import ListWardsInputDto, WardListItemDto
from core.application.ward.ports_out import WardRepository
from core.domain.ward.errors import WardNotFoundError
from core.infrastructure.persistence.base_repository import BaseReadRepository


class WardRepositoryImpl(
    BaseReadRepository[ListWardsInputDto, WardListItemDto, WardListItemDto],
    WardRepository,
):
    routine_prefix = "ward"
    item_model = WardListItemDto
    detail_model = WardListItemDto
    not_found = WardNotFoundError

    async def get_detail(self, id: UUID) -> WardListItemDto:
        """Không có endpoint chi tiết nên cũng không có function `ward_get`.

        Lớp cha sẽ gọi `ward_get` và nhận lỗi `UndefinedFunction` thành 500. Một dòng xã,
        phường chỉ có `id` và `name`, lấy cả trang là đủ, nên chặn ở đây để thành 404.
        """
        raise WardNotFoundError
