"""Luật chọn trạm: gần nhất mà còn chỗ; không còn chỗ nào thì nói thẳng là không có."""

from domain.dispatch import choose_station, distance_m
from domain.stations import ChargingStation, SwapCabinet


def charging(station_id: str, lat: float, lng: float, ports_total: int = 4) -> ChargingStation:
    return ChargingStation(
        station_id=station_id, lat=lat, lng=lng, ports_total=ports_total,
        ports_out_of_service=0, power_kw_per_port=11.0,
    )


def cabinet(station_id: str, lat: float, lng: float, batteries_full: int = 2) -> SwapCabinet:
    return SwapCabinet(
        station_id=station_id, lat=lat, lng=lng, slots_total=4,
        batteries_full=batteries_full, charge_seconds=600.0,
    )


def test_picks_nearest_with_free_capacity():
    near_full = charging("near", 21.001, 105.001, ports_total=1)
    near_full.claim_port("EV-0009")
    far_free = charging("far", 21.050, 105.050)
    assert choose_station(21.0, 105.0, [near_full, far_free]).station_id == "far"


def test_picks_the_nearer_of_two_free_stations():
    stations = [charging("far", 21.05, 105.05), charging("near", 21.001, 105.001)]
    assert choose_station(21.0, 105.0, stations).station_id == "near"


def test_skips_station_with_zero_ports():
    assert choose_station(21.0, 105.0, [charging("broken", 21.001, 105.001, ports_total=0)]) is None


def test_returns_none_when_nothing_available():
    assert choose_station(21.0, 105.0, []) is None


def test_empty_cabinet_is_not_a_destination():
    assert choose_station(21.0, 105.0, [cabinet("empty", 21.001, 105.001, batteries_full=0)]) is None


def test_charging_station_and_cabinet_compete_on_distance():
    mixed = [charging("far", 21.05, 105.05), cabinet("near", 21.001, 105.001)]
    assert choose_station(21.0, 105.0, mixed).station_id == "near"


def test_distance_between_two_known_points():
    # Hồ Hoàn Kiếm tới Lăng Bác, khoảng 3 km đường chim bay.
    metres = distance_m(21.0285, 105.8542, 21.0368, 105.8342)
    assert 2_000 < metres < 3_000


def test_queues_at_the_nearest_station_when_all_are_full():
    """Mọi trạm đều kín thì xe vẫn phải tới xếp hàng, chứ không chạy tiếp tới cạn pin.

    Không có luật này thì `queue_len` không bao giờ khác 0 và cảnh dồn trạm không hiện ra.
    """
    near = charging("near", 21.001, 105.001, ports_total=1)
    near.claim_port("EV-0001")
    far = charging("far", 21.050, 105.050, ports_total=1)
    far.claim_port("EV-0002")
    assert choose_station(21.0, 105.0, [near, far]).station_id == "near"


def test_full_station_loses_to_a_free_one_even_if_farther():
    near = charging("near", 21.001, 105.001, ports_total=1)
    near.claim_port("EV-0001")
    assert choose_station(21.0, 105.0, [near, charging("far", 21.05, 105.05)]).station_id == "far"


def test_unusable_station_is_never_queued_at():
    """Trạm không có trụ nào dùng được thì xếp hàng cũng vô nghĩa.

    Tủ hết pin cũng vậy: chờ một viên sạc xong mất hàng chục phút, thà chạy tiếp. Luật này
    có sẵn từ trước, chỉ trạm sạc mới cho xếp hàng.
    """
    assert choose_station(21.0, 105.0, [charging("broken", 21.001, 105.001, ports_total=0)]) is None
    assert choose_station(21.0, 105.0, [cabinet("empty", 21.001, 105.001, batteries_full=0)]) is None
