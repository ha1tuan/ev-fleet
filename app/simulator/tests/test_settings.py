"""Cấu hình: YAML là nền, biến môi trường đè lên, thiếu khóa thì về mặc định."""

from pathlib import Path

import pytest

from config.settings import Settings, load_settings


def write_yaml(tmp_path: Path, body: str = "") -> Path:
    path = tmp_path / "config.yaml"
    path.write_text(body, encoding="utf-8")
    return path


def test_env_overrides_yaml(tmp_path, monkeypatch):
    monkeypatch.setenv("DE_GRPC_ADDR", "10.0.0.5:50051")
    settings = load_settings(write_yaml(tmp_path, "de_grpc_addr: 127.0.0.1:50051\n"))
    assert settings.de_grpc_addr == "10.0.0.5:50051"


def test_defaults_when_yaml_missing_keys(tmp_path):
    settings = load_settings(write_yaml(tmp_path))
    assert settings.tick_seconds == 1.0
    assert settings.queue_max == 10_000
    assert settings.self_dispatch is True
    assert settings.schema_version == 1


def test_yaml_values_are_read(tmp_path):
    body = (
        "soc_low_pct: 15\n"
        "soc_target_pct: 90\n"
        "swap_seconds: 240\n"
        "use_gui: true\n"
        "bbox: [105.83, 21.01, 105.86, 21.04]\n"
        "fleet:\n  car: 30\n  motorbike: 20\n"
    )
    settings = load_settings(write_yaml(tmp_path, body))
    assert (settings.soc_low_pct, settings.soc_target_pct, settings.swap_seconds) == (15.0, 90.0, 240.0)
    assert settings.use_gui is True
    assert settings.bbox == (105.83, 21.01, 105.86, 21.04)
    assert settings.fleet == {"car": 30, "motorbike": 20}


def test_numeric_env_is_parsed(tmp_path, monkeypatch):
    monkeypatch.setenv("SIM_TICK_SECONDS", "0.5")
    monkeypatch.setenv("SIM_QUEUE_MAX", "25")
    settings = load_settings(write_yaml(tmp_path))
    assert settings.tick_seconds == 0.5
    assert settings.queue_max == 25


def test_boolean_env_accepts_words(tmp_path, monkeypatch):
    monkeypatch.setenv("SIM_SELF_DISPATCH", "false")
    assert load_settings(write_yaml(tmp_path)).self_dispatch is False


def test_bad_numeric_env_says_which_variable(tmp_path, monkeypatch):
    monkeypatch.setenv("SIM_TICK_SECONDS", "nhanh len")
    with pytest.raises(ValueError, match="SIM_TICK_SECONDS"):
        load_settings(write_yaml(tmp_path))


def test_missing_file_uses_all_defaults(tmp_path):
    settings = load_settings(tmp_path / "khong-co.yaml")
    assert settings == Settings()


def test_bbox_must_have_four_numbers(tmp_path):
    with pytest.raises(ValueError, match="bbox"):
        load_settings(write_yaml(tmp_path, "bbox: [105.83, 21.01]\n"))


def test_gui_knobs_have_defaults(tmp_path):
    """Mở GUI là để nhìn: chạy ngay, có độ trễ khung hình, xe phóng to."""
    settings = load_settings(tmp_path / "khong-co.yaml")
    assert settings.gui_delay_ms == 120
    assert settings.gui_vehicle_scale == 6.0
    assert settings.status_every == 10


def test_gui_knobs_from_env(tmp_path, monkeypatch):
    monkeypatch.setenv("SIM_GUI_DELAY_MS", "50")
    monkeypatch.setenv("SIM_STATUS_EVERY", "0")
    settings = load_settings(write_yaml(tmp_path))
    assert settings.gui_delay_ms == 50
    assert settings.status_every == 0
