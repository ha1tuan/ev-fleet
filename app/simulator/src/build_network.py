"""Cắt một vùng Hà Nội từ hanoi.osm.pbf rồi dựng mạng đường cho SUMO.

Chạy một lần, hoặc chạy lại khi đổi `bbox` trong config.yaml:

    python src/build_network.py

File sinh ra nằm trong build/, không vào git vì nặng.
"""

from __future__ import annotations

import os
import shutil
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

from config.settings import Settings, load_settings

SIMULATOR_DIR = Path(__file__).resolve().parents[1]
DEFAULT_SOURCE_PBF = SIMULATOR_DIR.parent / "hanoi-map" / "raw" / "hanoi.osm.pbf"

# Không dùng --geometry.remove: SUMO 1.25 vỡ vì assertion trong NBEdge::getAngleAtNode
# khi gộp hình học trên dữ liệu OSM Hà Nội. Tuỳ chọn đó chỉ làm file nhỏ hơn, không đổi mạng đường.
NETCONVERT_OPTIONS = [
    "--ramps.guess",
    "--junctions.join",
    "--tls.guess-signals",
    "--keep-edges.by-vclass",
    "passenger,motorcycle",
    "--remove-edges.isolated",
]


class BuildError(RuntimeError):
    """Hỏng vì thiếu công cụ hoặc thiếu dữ liệu, kèm cách sửa."""


@dataclass(frozen=True)
class BuildPlan:
    """Những file sẽ sinh ra."""

    source_pbf: Path
    build_dir: Path
    area_xml: Path
    net_xml: Path


def find_netconvert() -> Path:
    """Tìm netconvert trong PATH, rồi tới $SUMO_HOME/bin."""
    found = shutil.which("netconvert")
    if found:
        return Path(found)
    sumo_home = os.environ.get("SUMO_HOME")
    if sumo_home:
        candidate = Path(sumo_home) / "bin" / "netconvert"
        if candidate.exists():
            return candidate
    raise BuildError(
        "Không tìm thấy netconvert. Cài SUMO rồi chạy lại:\n"
        "    sudo apt install -y sumo sumo-tools\n"
        "Hoặc đặt biến môi trường SUMO_HOME trỏ vào thư mục cài SUMO."
    )


def plan_build(source_pbf: Path | None = None, build_dir: Path | None = None) -> BuildPlan:
    """Kiểm tra dữ liệu nguồn và dọn chỗ cho file sinh ra."""
    source_pbf = Path(source_pbf) if source_pbf is not None else DEFAULT_SOURCE_PBF
    if not source_pbf.exists():
        raise BuildError(
            f"Không có {source_pbf.name} ở {source_pbf.parent}. "
            "File bản đồ nặng nên không nằm trong git, phải tải về trước."
        )
    build_dir = Path(build_dir) if build_dir is not None else SIMULATOR_DIR / "build"
    build_dir.mkdir(parents=True, exist_ok=True)
    return BuildPlan(
        source_pbf=source_pbf,
        build_dir=build_dir,
        area_xml=build_dir / "area.osm.xml",
        net_xml=build_dir / "hanoi.net.xml",
    )


# Loại đường ô tô và xe máy đi được. Cắt cả Hà Nội mà ôm cả lối đi bộ, bậc thang, đường mòn
# thì file OSM phình gấp mấy lần, netconvert chậm hẳn, rồi cũng bị loại ở bước sau.
DRIVABLE_HIGHWAYS = frozenset({
    "motorway", "motorway_link", "trunk", "trunk_link", "primary", "primary_link",
    "secondary", "secondary_link", "tertiary", "tertiary_link",
    "residential", "living_street", "unclassified", "service", "road", "busway",
})


def cut_area(plan: BuildPlan, bbox: tuple[float, float, float, float]) -> None:
    """Cắt những con đường nằm trọn trong hộp ra một file XML cho netconvert đọc.

    Chỉ giữ way có thẻ `highway`: sông ngòi và ranh giới hành chính không phải đường cho xe chạy.

    Giữ way khi **mọi** nút của nó nằm trong hộp, không phải khi có một nút nào đó nằm trong.
    Cách lỏng kia kéo theo cả quốc lộ chỉ chạm hộp rồi chạy tiếp hàng chục cây số.

    Hai lượt, viết bằng `SimpleWriter` chứ không dùng `ForwardReferenceWriter`: writer đó kéo
    theo cả những way khác dùng chung nút với way mình giữ, và cứ thế lan ra — đo được là mạng
    đường phình từ hộp 4x4 km lên 54x37 km, tức cả tỉnh.
    """
    import osmium  # noqa: PLC0415 — thư viện nặng, chỉ cần khi thật sự cắt bản đồ

    west, south, east, north = bbox
    plan.area_xml.unlink(missing_ok=True)

    def inside(location) -> bool:
        return west <= location.lon <= east and south <= location.lat <= north

    # Lượt 1: chọn way, nhớ luôn những nút chúng nhắc tới.
    keep_ways: set[int] = set()
    keep_nodes: set[int] = set()
    for obj in osmium.FileProcessor(str(plan.source_pbf)).with_locations("flex_mem"):
        if not isinstance(obj, osmium.osm.Way) or obj.tags.get("highway") not in DRIVABLE_HIGHWAYS:
            continue
        locations = [node.location for node in obj.nodes if node.location.valid()]
        if locations and all(inside(location) for location in locations):
            keep_ways.add(obj.id)
            keep_nodes.update(node.ref for node in obj.nodes)

    # Lượt 2: ghi đúng những gì đã chọn, không hơn.
    with osmium.SimpleWriter(str(plan.area_xml)) as writer:
        for obj in osmium.FileProcessor(str(plan.source_pbf)):
            if isinstance(obj, osmium.osm.Node) and obj.id in keep_nodes:
                writer.add_node(obj)
            elif isinstance(obj, osmium.osm.Way) and obj.id in keep_ways:
                writer.add_way(obj)


def run_netconvert(plan: BuildPlan) -> None:
    netconvert = find_netconvert()
    command = [str(netconvert), "--osm-files", str(plan.area_xml), "-o", str(plan.net_xml), *NETCONVERT_OPTIONS]
    result = subprocess.run(command, capture_output=True, text=True, check=False)
    if result.returncode != 0:
        raise BuildError(f"netconvert hỏng:\n{result.stderr.strip()}")


def count_net(net_xml: Path) -> tuple[int, int]:
    """Đếm nút và cạnh trong mạng đường vừa dựng."""
    import xml.etree.ElementTree as ET  # noqa: PLC0415 — chỉ dùng để đếm sau khi dựng xong

    root = ET.parse(net_xml).getroot()
    junctions = sum(1 for _ in root.iter("junction"))
    edges = sum(1 for edge in root.iter("edge") if edge.get("function") != "internal")
    return junctions, edges


def main(settings: Settings | None = None) -> int:
    settings = settings or load_settings()
    try:
        plan = plan_build()
        print(f"Cắt vùng {settings.bbox} từ {plan.source_pbf.name} ...")
        cut_area(plan, settings.bbox)
        print("Dựng mạng đường bằng netconvert ...")
        run_netconvert(plan)
    except BuildError as err:
        print(f"Lỗi: {err}", file=sys.stderr)
        return 1
    junctions, edges = count_net(plan.net_xml)
    print(f"Xong: {plan.net_xml} — {junctions} nút, {edges} cạnh")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
