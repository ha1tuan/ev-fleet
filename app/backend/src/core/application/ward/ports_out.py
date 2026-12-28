"""Interface của xã, phường, `infrastructure` hiện thực."""

from core.application.shared.ports_out import ReadRepository
from core.application.ward.dto import ListWardsInputDto, WardListItemDto


class WardRepository(ReadRepository[ListWardsInputDto, WardListItemDto, WardListItemDto]): ...
