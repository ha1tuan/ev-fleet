"""Đọc cấu hình từ file .env trong thư mục app và từ biến môi trường."""

import os
from pathlib import Path
from typing import Annotated, Literal

from pydantic import (
    AfterValidator,
    BaseModel,
    ConfigDict,
    Field,
    SecretStr,
    ValidationError,
    ValidationInfo,
    field_validator,
)

ENV_FILE = Path(__file__).parents[3] / ".env"


class SettingsError(Exception):
    """Cấu hình thiếu hoặc sai. Không bao giờ chứa giá trị, vì có thể là mật khẩu."""


def _starts_with(*schemes: str) -> AfterValidator:
    """Dùng cho cả `SecretStr` (chuỗi kết nối) và `str` (địa chỉ không phải bí mật)."""

    def check[T: (SecretStr, str)](value: T) -> T:
        text = value.get_secret_value() if isinstance(value, SecretStr) else value
        if not text.startswith(schemes):
            raise ValueError("sai dạng")
        return value

    return AfterValidator(check)


class Settings(BaseModel):
    # Tên trường viết hoa là tên biến trong .env.
    model_config = ConfigDict(frozen=True, hide_input_in_errors=True)

    database_url: Annotated[SecretStr, _starts_with("postgresql://", "postgres://")]
    cache_backend: Literal["memory", "redis"] = "memory"
    redis_url: Annotated[SecretStr, _starts_with("redis://", "rediss://")] | None = Field(
        default=None, validate_default=True
    )

    # Địa chỉ GraphHopper không phải bí mật, nên là `str`: nó cần hiện trong log khi dịch vụ chết.
    graphhopper_url: Annotated[str, _starts_with("http://", "https://")] = "http://127.0.0.1:8989"

    @field_validator("redis_url")
    @classmethod
    def _required_for_redis(cls, value: SecretStr | None, info: ValidationInfo) -> SecretStr | None:
        if value is None and info.data.get("cache_backend") == "redis":
            raise ValueError("thiếu")
        return value


def read_env(path: Path = ENV_FILE) -> dict[str, str]:
    """Gộp file .env với biến môi trường, biến môi trường được ưu tiên."""
    values: dict[str, str] = {}
    try:
        lines = path.read_text(encoding="utf-8-sig").splitlines()
    except FileNotFoundError:
        lines = []
    except UnicodeDecodeError:
        raise SettingsError(f"{path} phải lưu bằng mã UTF-8") from None
    for line in lines:
        name, equals, value = line.strip().removeprefix("export ").partition("=")
        if not equals or name.startswith("#"):
            continue
        value = value.strip()
        if len(value) >= 2 and value[0] == value[-1] and value[0] in "'\"":
            value = value[1:-1]
        values[name.strip()] = value
    return values | dict(os.environ)


def load_settings(path: Path = ENV_FILE) -> Settings:
    env = read_env(path)
    # Biến để trống coi như không khai báo.
    values = {name: env[name.upper()] for name in Settings.model_fields if env.get(name.upper())}
    try:
        return Settings.model_validate(values)
    except ValidationError as exc:
        names = ", ".join(str(error["loc"][0]).upper() for error in exc.errors())
        raise SettingsError(f"Thiếu hoặc sai dạng: {names}. Xem mẫu trong .env.example.") from None
