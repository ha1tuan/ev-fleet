"""Hình dạng JSON của GraphHopper, không phải hình dạng của ta.

Chỉ khai những trường có dùng. GraphHopper trả thêm `weight`, `legs`, `transfers`, `hints`,
`info`; để Pydantic bỏ qua chúng.
"""

from pydantic import BaseModel, ConfigDict, Field


class GraphHopperPointsDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    # GraphHopper dùng [kinh độ, vĩ độ], ngược với `{lat, lng}` của ta.
    coordinates: list[list[float]]


class GraphHopperRouteDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    distance: float
    """Mét."""
    time: int
    """Mili giây, không phải giây."""
    points: GraphHopperPointsDto
    bbox: list[float] = Field(min_length=4, max_length=4)
    """`[min_lng, min_lat, max_lng, max_lat]`."""


class GraphHopperPathsDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    paths: list[GraphHopperRouteDto]


class GraphHopperHintDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    details: str | None = None
    point_index: int | None = None
    """Vị trí của điểm gây lỗi: 0 là điểm đi, từ 1 trở đi là đích."""


class GraphHopperErrorDto(BaseModel):
    model_config = ConfigDict(frozen=True)

    message: str | None = None
    hints: tuple[GraphHopperHintDto, ...] = ()
