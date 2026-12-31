"""Dựng mạng đường: báo lỗi rõ ràng khi thiếu công cụ hoặc thiếu dữ liệu, thay vì vỡ giữa chừng."""

import re

import osmium
import pytest

from build_network import BuildError, cut_area, find_netconvert, plan_build


def write_two_roads(tmp_path, tag_inside=("highway", "residential")):
    """Dựng một file OSM nhỏ: một đường trong hộp, một đường xa hẳn bên ngoài."""
    path = tmp_path / "hanoi.osm.pbf"
    with osmium.SimpleWriter(str(path)) as writer:
        writer.add_node(osmium.osm.mutable.Node(id=1, location=(105.845, 21.025)))
        writer.add_node(osmium.osm.mutable.Node(id=2, location=(105.850, 21.030)))
        writer.add_node(osmium.osm.mutable.Node(id=3, location=(106.500, 21.500)))
        writer.add_node(osmium.osm.mutable.Node(id=4, location=(106.510, 21.510)))
        writer.add_way(
            osmium.osm.mutable.Way(id=10, nodes=[1, 2], tags={tag_inside[0]: tag_inside[1], "name": "trong-hop"})
        )
        writer.add_way(
            osmium.osm.mutable.Way(id=11, nodes=[3, 4], tags={"highway": "residential", "name": "ngoai-hop"})
        )
    return path


def read_osm(path):
    """Đọc lại file đã cắt: tên các đường và số nút."""
    ways, nodes = [], []
    for obj in osmium.FileProcessor(str(path)):
        if obj.is_way():
            ways.append(obj.tags.get("name", str(obj.id)))
        elif obj.is_node():
            nodes.append(obj.id)
    return {"ways": ways, "nodes": nodes}


def test_missing_netconvert_says_how_to_install(monkeypatch):
    monkeypatch.setattr("shutil.which", lambda _name: None)
    monkeypatch.delenv("SUMO_HOME", raising=False)
    with pytest.raises(BuildError, match="apt install"):
        find_netconvert()


def test_netconvert_found_in_sumo_home(tmp_path, monkeypatch):
    tool = tmp_path / "bin" / "netconvert"
    tool.parent.mkdir(parents=True)
    tool.write_text("#!/bin/sh\n", encoding="utf-8")
    tool.chmod(0o755)
    monkeypatch.setattr("shutil.which", lambda _name: None)
    monkeypatch.setenv("SUMO_HOME", str(tmp_path))
    assert find_netconvert() == tool


def test_missing_pbf_names_the_file(tmp_path):
    with pytest.raises(BuildError, match=re.escape("hanoi.osm.pbf")):
        plan_build(source_pbf=tmp_path / "hanoi.osm.pbf", build_dir=tmp_path / "build")


def test_plan_lists_the_output_files(tmp_path):
    source = tmp_path / "hanoi.osm.pbf"
    source.write_bytes(b"")
    plan = plan_build(source_pbf=source, build_dir=tmp_path / "build")
    assert plan.area_xml.name == "area.osm.xml"
    assert plan.net_xml.name == "hanoi.net.xml"
    assert plan.build_dir.is_dir()


def test_cut_area_keeps_only_roads_inside_the_box(tmp_path):
    """Hai con đường, một trong hộp một ngoài hộp: chỉ con trong hộp được giữ, kèm đủ nút của nó."""
    source = write_two_roads(tmp_path)
    plan = plan_build(source_pbf=source, build_dir=tmp_path / "build")
    cut_area(plan, bbox=(105.84, 21.02, 105.86, 21.04))
    kept = read_osm(plan.area_xml)
    assert kept["ways"] == ["trong-hop"]
    assert len(kept["nodes"]) == 2


def test_cut_area_drops_a_road_with_one_end_far_outside(tmp_path):
    """Con đường vắt qua biên kéo theo cả đầu kia, có khi cách hộp hàng chục cây số.

    Giữ nó thì mạng đường phình ra khỏi hộp và xe rải quá mỏng, không còn giao thông để mô phỏng.
    """
    path = tmp_path / "hanoi.osm.pbf"
    with osmium.SimpleWriter(str(path)) as writer:
        writer.add_node(osmium.osm.mutable.Node(id=1, location=(105.845, 21.025)))
        writer.add_node(osmium.osm.mutable.Node(id=2, location=(106.500, 21.500)))
        writer.add_way(
            osmium.osm.mutable.Way(id=10, nodes=[1, 2], tags={"highway": "trunk", "name": "vat-qua-bien"})
        )
    plan = plan_build(source_pbf=path, build_dir=tmp_path / "build")
    cut_area(plan, bbox=(105.84, 21.02, 105.86, 21.04))
    assert read_osm(plan.area_xml)["ways"] == []


def test_cut_area_skips_ways_without_highway_tag(tmp_path):
    """Ranh giới hành chính, sông ngòi nằm trong hộp cũng không phải đường cho xe chạy."""
    source = write_two_roads(tmp_path, tag_inside=("waterway", "river"))
    plan = plan_build(source_pbf=source, build_dir=tmp_path / "build")
    cut_area(plan, bbox=(105.84, 21.02, 105.86, 21.04))
    assert read_osm(plan.area_xml)["ways"] == []


def test_cut_area_does_not_follow_a_shared_node_out_of_the_box(tmp_path):
    """Con đường ngoài hộp dùng chung một nút với con đường trong hộp không được kéo theo.

    Đây là cách mạng đường phình từ 4x4 km lên cả tỉnh: đi theo nút dùng chung thì lan mãi.
    """
    path = tmp_path / "hanoi.osm.pbf"
    with osmium.SimpleWriter(str(path)) as writer:
        writer.add_node(osmium.osm.mutable.Node(id=1, location=(105.845, 21.025)))
        writer.add_node(osmium.osm.mutable.Node(id=2, location=(105.850, 21.030)))
        writer.add_node(osmium.osm.mutable.Node(id=3, location=(106.500, 21.500)))
        writer.add_way(
            osmium.osm.mutable.Way(id=10, nodes=[1, 2], tags={"highway": "residential", "name": "trong-hop"})
        )
        # Dùng chung nút 2, nhưng đầu kia ở tận đâu.
        writer.add_way(
            osmium.osm.mutable.Way(id=11, nodes=[2, 3], tags={"highway": "trunk", "name": "lan-ra-xa"})
        )
    plan = plan_build(source_pbf=path, build_dir=tmp_path / "build")
    cut_area(plan, bbox=(105.84, 21.02, 105.86, 21.04))
    kept = read_osm(plan.area_xml)
    assert kept["ways"] == ["trong-hop"]
    assert 3 not in kept["nodes"]


@pytest.mark.parametrize("kind", ["footway", "steps", "path", "cycleway", "pedestrian", "track"])
def test_cut_area_skips_ways_no_car_can_use(tmp_path, kind):
    """Lối đi bộ, bậc thang, đường mòn: cắt cả Hà Nội mà ôm hết thì file phình gấp mấy lần vô ích."""
    source = write_two_roads(tmp_path, tag_inside=("highway", kind))
    plan = plan_build(source_pbf=source, build_dir=tmp_path / "build")
    cut_area(plan, bbox=(105.84, 21.02, 105.86, 21.04))
    assert read_osm(plan.area_xml)["ways"] == []


@pytest.mark.parametrize("kind", ["motorway", "trunk", "primary", "secondary", "residential",
                                  "living_street", "unclassified", "motorway_link"])
def test_cut_area_keeps_every_road_a_car_can_use(tmp_path, kind):
    source = write_two_roads(tmp_path, tag_inside=("highway", kind))
    plan = plan_build(source_pbf=source, build_dir=tmp_path / "build")
    cut_area(plan, bbox=(105.84, 21.02, 105.86, 21.04))
    assert read_osm(plan.area_xml)["ways"] == ["trong-hop"]
