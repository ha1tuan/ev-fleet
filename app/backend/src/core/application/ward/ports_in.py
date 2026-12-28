"""Interface use case của xã, phường, `api` gọi vào."""

from core.application.shared.ports_in import ReadUseCase
from core.application.ward.dto import ListWardsInputDto, WardListItemDto


class WardUseCase(ReadUseCase[ListWardsInputDto, WardListItemDto, WardListItemDto]): ...
