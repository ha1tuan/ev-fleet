"""Request của xã, phường. Giới hạn phải khớp `contracts/openapi.yaml`."""

from typing import Literal

from api.controller.shared.request import PageRequest


class ListWardsRequest(PageRequest):
    sort_by: Literal["name"] = "name"
    sort_dir: Literal["asc", "desc"] = "asc"
