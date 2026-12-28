"""So giới hạn của class request với contracts/openapi.yaml."""

from typing import Any, Literal, get_args, get_origin

import yaml
from annotated_types import Ge, Le, MaxLen
from conftest import REPO
from pydantic import BaseModel
from pydantic.fields import FieldInfo


def describe_field(field: FieldInfo) -> dict[str, Any]:
    """Giới hạn của một trường trong request, viết theo tên của OpenAPI."""
    described: dict[str, Any] = {}

    def visit(annotation: Any, metadata: Any) -> None:
        for item in metadata:
            if isinstance(item, FieldInfo):
                visit(None, item.metadata)
            elif isinstance(item, Ge):
                described["minimum"] = item.ge
            elif isinstance(item, Le):
                described["maximum"] = item.le
            elif isinstance(item, MaxLen):
                described["maxLength"] = item.max_length
        if get_origin(annotation) is Literal:
            described["enum"] = list(get_args(annotation))
            return
        for arg in get_args(annotation):
            if hasattr(arg, "__metadata__"):
                visit(arg.__origin__, arg.__metadata__)
            elif get_origin(arg) is not None:
                visit(arg, ())

    visit(field.annotation, field.metadata)
    # Trường bắt buộc không có default; `field.default` khi đó là PydanticUndefined chứ
    # không phải None, nên phải hỏi `is_required()` thay vì so với None.
    if not field.is_required() and field.default is not None:
        described["default"] = field.default
    return described


def assert_request_matches_contract(path: str, request: type[BaseModel]) -> None:
    """Giới hạn nằm ở hai nơi, phải khớp nhau từng trường."""
    contract = yaml.safe_load((REPO / "contracts/openapi.yaml").read_text(encoding="utf-8"))
    parameters = contract["paths"][path]["get"]["parameters"]
    keys = {"enum", "minimum", "maximum", "maxLength", "default"}
    declared = {p["name"]: {k: v for k, v in p["schema"].items() if k in keys} for p in parameters}
    actual = {name: describe_field(field) for name, field in request.model_fields.items()}
    assert actual == declared
