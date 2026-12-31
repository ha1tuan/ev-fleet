"""Bản đồ dùng chung cho test.

Test cần một mạng đường CÓ phép chiếu địa lý (netgenerate không cho). Trước đây test mượn
`build/hanoi.net.xml`, nhưng file đó to nhỏ tuỳ `bbox` người dùng đặt: khi vùng mô phỏng là cả
Hà Nội thì mỗi lần khởi động SUMO mất gần một phút, cả bộ test thành hàng chục phút. Vì vậy test
có bản đồ riêng, cố định và bé: 2x2 km quanh Hồ Hoàn Kiếm, dựng một lần rồi dùng lại.
"""

import shutil
from pathlib import Path

import pytest

SIMULATOR_DIR = Path(__file__).resolve().parents[1]
TEST_NET_DIR = SIMULATOR_DIR / "build" / "test-net"
TEST_NET = TEST_NET_DIR / "hanoi.net.xml"
TEST_BBOX = (105.8450, 21.0150, 105.8650, 21.0350)


@pytest.fixture(scope="session")
def geo_net() -> Path:
    """Đường dẫn bản đồ test. Dựng lần đầu mất chừng 15 giây, sau đó dùng lại ngay."""
    if TEST_NET.exists():
        return TEST_NET
    if shutil.which("sumo") is None or shutil.which("netconvert") is None:
        pytest.skip("may chua cai SUMO")

    from build_network import BuildError, cut_area, plan_build, run_netconvert

    try:
        plan = plan_build(build_dir=TEST_NET_DIR)
        cut_area(plan, TEST_BBOX)
        run_netconvert(plan)
    except BuildError as err:
        pytest.skip(f"khong dung duoc ban do test: {err}")
    return TEST_NET
