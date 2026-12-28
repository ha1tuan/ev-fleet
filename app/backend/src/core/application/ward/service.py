"""Đọc xã, phường."""

from core.application.shared.services import BaseReadService
from core.application.ward.dto import ListWardsInputDto, WardListItemDto
from core.application.ward.ports_in import WardUseCase


class WardServiceImpl(
    BaseReadService[ListWardsInputDto, WardListItemDto, WardListItemDto],
    WardUseCase,
):
    """Ranh giới hành chính gần như không đổi nên cache được cả giờ."""

    cache_namespace = "ward"
    cache_ttl_s = 3600
