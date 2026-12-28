"""Chặn module gọi nhau sai chỗ. Chiều giữa các tầng do .importlinter kiểm tra."""

import ast
from pathlib import Path

SRC = Path(__file__).parents[1] / "src"
ROOTS = {"api", "core", "host"}

# Module nào được gọi module nào, và chỉ gọi từ infrastructure/gateway/<module>.
ALLOWED: dict[str, set[str]] = {
    "h3grid": set(),
    "ward": set(),
    "hitl": set(),
    "routing": set(),
    "demand": {"h3grid"},
    "station": {"h3grid", "demand", "hitl"},
    "dispatch": {"h3grid", "routing", "demand", "station", "hitl"},
    "scorecard": {"h3grid", "station", "dispatch"},
    "planning": {"h3grid", "demand", "station", "scorecard", "hitl"},
    "scenario": {"station", "dispatch", "planning", "hitl"},
}


def owner(parts: list[str]) -> str | None:
    """Tên module nghiệp vụ trong đường dẫn import, None nếu là phần dùng chung."""
    return next((p for p in parts if p in ALLOWED), None)


def imports(source: str, package: list[str]) -> list[list[str]]:
    found = []
    for node in ast.walk(ast.parse(source)):
        if isinstance(node, ast.Import):
            found += [a.name.split(".") for a in node.names]
        elif isinstance(node, ast.ImportFrom):
            base = package[: len(package) - node.level + 1] if node.level else []
            base = base + (node.module.split(".") if node.module else [])
            found += [[*base, a.name] for a in node.names]
    return [f for f in found if f[0] in ROOTS]


def violations(path: str, source: str) -> list[str]:
    package = path.split("/")[:-1]
    me = owner(package)
    if me is None:  # host, middleware, persistence, services: không thuộc module nào
        return []
    bad = []
    for target in imports(source, package):
        other = owner(target)
        if other in (None, me):
            continue
        via_gateway = "gateway" in package and target[:2] == ["core", "application"]
        if not (via_gateway and other in ALLOWED[me]):
            bad.append(f"{path}: {'.'.join(target)}")
    return bad


def test_modules_only_call_allowed_modules() -> None:
    files = list(SRC.rglob("*.py"))
    assert files
    bad = []
    for f in files:
        bad += violations(f.relative_to(SRC).as_posix(), f.read_text(encoding="utf-8"))
    assert bad == []


def test_allowed_has_no_cycle() -> None:
    done: set[str] = set()
    while len(done) < len(ALLOWED):
        ready = {m for m, deps in ALLOWED.items() if m not in done and deps <= done}
        assert ready, f"vòng phụ thuộc trong: {set(ALLOWED) - done}"
        done |= ready


def test_checker_catches_bad_imports() -> None:
    app = "core/application/dispatch/reserve.py"
    gateway = "core/infrastructure/gateway/dispatch/station.py"
    good = "from core.application.station import ports_in"
    assert violations(gateway, good) == []
    assert violations(app, good)
    assert violations(app, "from ..station import ports_in")
    assert violations(app, "from core.domain import station")
    assert violations(app, "import core.domain.station")
    assert violations(app, "from ...domain.dispatch import x") == []
    assert violations(gateway, "from core.application.scenario import x")
    assert violations(gateway, "from core.infrastructure.repositories.station import x")


def test_checker_sees_real_roots() -> None:
    assert imports("import core.domain.station", []) == [["core", "domain", "station"]]
