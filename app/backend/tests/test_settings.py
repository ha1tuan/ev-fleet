import socket
from pathlib import Path

import pytest

from core.infrastructure.services.cache.memory_cache import MemoryCache
from core.infrastructure.services.cache.redis_cache import RedisCache
from host.cache import create_cache
from host.main import check_connections
from host.settings import Settings, SettingsError, load_settings, read_env

DATABASE = "postgresql://ev:p%40ss@127.0.0.1:5432/evfleet"
REDIS = "redis://127.0.0.1:6379/0"


@pytest.fixture(autouse=True)
def clean_env(monkeypatch: pytest.MonkeyPatch) -> None:
    for name in ("DATABASE_URL", "REDIS_URL", "CACHE_BACKEND", "GRAPHHOPPER_URL"):
        monkeypatch.delenv(name, raising=False)


def write(tmp_path: Path, text: str, encoding: str = "utf-8") -> Path:
    path = tmp_path / ".env"
    path.write_text(text, encoding=encoding)
    return path


def test_reads_both_connections(tmp_path: Path) -> None:
    settings = load_settings(write(tmp_path, f"DATABASE_URL={DATABASE}\nREDIS_URL={REDIS}\n"))
    assert settings.database_url.get_secret_value() == DATABASE
    assert settings.redis_url.get_secret_value() == REDIS


def test_env_file_syntax(tmp_path: Path) -> None:
    text = "# ghi chú\n\nexport A=1\nB = 'x y'\nC=\"a#b=c\"\nD=\nkhông có dấu bằng\nE=a#b\n"
    env = read_env(write(tmp_path, text, "utf-8-sig"))
    assert {k: env.get(k) for k in "ABCDE"} == {
        "A": "1",
        "B": "x y",
        "C": "a#b=c",
        "D": "",
        "E": "a#b",
    }


def test_real_environment_wins(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    path = write(tmp_path, f"DATABASE_URL={DATABASE}\nREDIS_URL={REDIS}\n")
    monkeypatch.setenv("REDIS_URL", "redis://cache:6379/1")
    assert load_settings(path).redis_url.get_secret_value() == "redis://cache:6379/1"


def test_missing_file_uses_environment(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("DATABASE_URL", DATABASE)
    monkeypatch.setenv("REDIS_URL", REDIS)
    assert load_settings(tmp_path / "không có").database_url.get_secret_value() == DATABASE


@pytest.mark.parametrize(
    ("text", "wrong"),
    [
        ("CACHE_BACKEND=redis", ["DATABASE_URL", "REDIS_URL"]),
        (f"DATABASE_URL={DATABASE}\nCACHE_BACKEND=redis", ["REDIS_URL"]),
        (f"DATABASE_URL={DATABASE}\nCACHE_BACKEND=redis\nREDIS_URL=", ["REDIS_URL"]),
        (f"DATABASE_URL={DATABASE}\nCACHE_BACKEND=secret", ["CACHE_BACKEND"]),
        (f"DATABASE_URL=\nREDIS_URL={REDIS}", ["DATABASE_URL"]),
        (f"DATABASE_URL=ev:secret@localhost/x\nREDIS_URL={REDIS}", ["DATABASE_URL"]),
        (f"DATABASE_URL={DATABASE}\nREDIS_URL=secret@localhost", ["REDIS_URL"]),
    ],
)
def test_error_names_variables_without_values(tmp_path: Path, text: str, wrong: list[str]) -> None:
    with pytest.raises(SettingsError) as error:
        load_settings(write(tmp_path, text))
    message = str(error.value)
    assert [n for n in ("DATABASE_URL", "REDIS_URL", "CACHE_BACKEND") if n in message] == wrong
    assert "secret" not in message
    assert ".env.example" in message


@pytest.mark.parametrize("redis", ["", "REDIS_URL=\n", f"REDIS_URL={REDIS}\n"])
def test_memory_cache_is_default_and_needs_no_redis(tmp_path: Path, redis: str) -> None:
    settings = load_settings(write(tmp_path, f"DATABASE_URL={DATABASE}\n{redis}"))
    assert settings.cache_backend == "memory"
    assert isinstance(create_cache(settings), MemoryCache)


def test_redis_cache_when_selected(tmp_path: Path) -> None:
    text = f"DATABASE_URL={DATABASE}\nREDIS_URL={REDIS}\nCACHE_BACKEND=redis\n"
    assert isinstance(create_cache(load_settings(write(tmp_path, text))), RedisCache)


def test_utf16_file_has_clear_error(tmp_path: Path) -> None:
    with pytest.raises(SettingsError, match="UTF-8"):
        read_env(write(tmp_path, "A=1", "utf-16"))


def test_graphhopper_url_defaults_to_local(tmp_path: Path) -> None:
    settings = load_settings(write(tmp_path, f"DATABASE_URL={DATABASE}\n"))
    assert settings.graphhopper_url == "http://127.0.0.1:8989"


def test_graphhopper_url_from_env(tmp_path: Path) -> None:
    text = f"DATABASE_URL={DATABASE}\nGRAPHHOPPER_URL=http://gh:8989\n"
    assert load_settings(write(tmp_path, text)).graphhopper_url == "http://gh:8989"


@pytest.mark.parametrize("value", ["gh:8989", "ftp://gh:8989", "127.0.0.1:8989"])
def test_graphhopper_url_must_be_http(tmp_path: Path, value: str) -> None:
    text = f"DATABASE_URL={DATABASE}\nGRAPHHOPPER_URL={value}\n"
    with pytest.raises(SettingsError, match="GRAPHHOPPER_URL"):
        load_settings(write(tmp_path, text))


def test_password_is_hidden_when_printed() -> None:
    settings = Settings(database_url=DATABASE, redis_url=REDIS)
    assert "p%40ss" not in f"{settings!r} {settings}"


def test_example_file_is_valid() -> None:
    example = Path(__file__).parents[2] / ".env.example"
    load_settings(example)
    assert read_env(example)["TEST_DATABASE_URL"] != read_env(example)["DATABASE_URL"]


async def test_check_reports_each_service() -> None:
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    settings = Settings(
        database_url=f"postgresql://ev:hidden-pw@127.0.0.1:{port}/x",
        redis_url=f"redis://:hidden-pw@127.0.0.1:{port}/0",
        cache_backend="redis",
    )
    results = await check_connections(settings)
    assert results["PostgreSQL"]
    assert results["Redis"]
    assert "hidden-pw" not in str(results)

    memory = settings.model_copy(update={"cache_backend": "memory"})
    assert (await check_connections(memory)).keys() == {"PostgreSQL"}


async def test_graphhopper_only_checked_when_asked() -> None:
    """Đường khởi động không kiểm GraphHopper, nếu không app sẽ chết khi dịch vụ đó tắt."""
    with socket.socket() as s:
        s.bind(("127.0.0.1", 0))
        port = s.getsockname()[1]
    settings = Settings(
        database_url=f"postgresql://ev:hidden-pw@127.0.0.1:{port}/x",
        graphhopper_url=f"http://127.0.0.1:{port}",
    )
    assert (await check_connections(settings)).keys() == {"PostgreSQL"}

    checked = await check_connections(settings, include_graphhopper=True)
    assert checked.keys() == {"PostgreSQL", "GraphHopper"}
    assert checked["GraphHopper"]
    assert "hidden-pw" not in str(checked)
