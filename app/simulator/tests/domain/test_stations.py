"""Trạm sạc và tủ đổi pin: sức chứa không bao giờ âm, hàng đợi có thật, pin tháo ra được sạc lại."""

import pytest

from domain.stations import ChargingStation, SwapCabinet

HOAN_KIEM = (21.0285, 105.8542)


def charging(**patch) -> ChargingStation:
    args = dict(
        station_id="0f6a1d9c-5f1e-4a2b-8c3d-4e5f6a7b8c9d",
        lat=HOAN_KIEM[0],
        lng=HOAN_KIEM[1],
        ports_total=4,
        ports_out_of_service=0,
        power_kw_per_port=11.0,
    )
    args.update(patch)
    return ChargingStation(**args)


def cabinet(**patch) -> SwapCabinet:
    args = dict(
        station_id="1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5d",
        lat=HOAN_KIEM[0],
        lng=HOAN_KIEM[1],
        slots_total=4,
        batteries_full=2,
        charge_seconds=600.0,
    )
    args.update(patch)
    return SwapCabinet(**args)


def test_last_port_goes_to_one_vehicle_only():
    station = charging(ports_total=1)
    assert station.claim_port("EV-0001") is True
    assert station.claim_port("EV-0002") is False
    assert station.free_ports() == 0
    station.enqueue("EV-0002")
    assert station.queue_len() == 1


def test_out_of_service_ports_never_free():
    assert charging(ports_total=4, ports_out_of_service=4).free_ports() == 0
    assert charging(ports_total=2, ports_out_of_service=5).free_ports() == 0


def test_releasing_a_port_lets_the_queue_move_up():
    station = charging(ports_total=1)
    station.claim_port("EV-0001")
    station.enqueue("EV-0002")
    station.release("EV-0001")
    assert station.free_ports() == 1
    assert station.pop_from_queue() == "EV-0002"
    assert station.queue_len() == 0


def test_claiming_twice_does_not_take_two_ports():
    station = charging(ports_total=2)
    station.claim_port("EV-0001")
    station.claim_port("EV-0001")
    assert station.ports_charging() == 1


def test_enqueue_twice_keeps_one_place_in_line():
    station = charging(ports_total=0)
    station.enqueue("EV-0001")
    station.enqueue("EV-0001")
    assert station.queue_len() == 1


def test_releasing_an_unknown_vehicle_is_harmless():
    station = charging(ports_total=1)
    station.release("EV-9999")
    assert station.free_ports() == 1


def test_tick_adds_energy_to_every_charging_vehicle():
    station = charging(ports_total=2, power_kw_per_port=11.0)
    station.claim_port("EV-0001")
    station.claim_port("EV-0002")
    gained = station.tick(3_600.0)
    assert gained == {"EV-0001": pytest.approx(11_000.0), "EV-0002": pytest.approx(11_000.0)}


def test_power_kw_counts_only_ports_in_use():
    station = charging(ports_total=4, power_kw_per_port=11.0)
    station.claim_port("EV-0001")
    assert station.power_kw() == pytest.approx(11.0)


def test_swap_returns_empty_battery_to_charge():
    cab = cabinet(slots_total=4, batteries_full=1, charge_seconds=600.0)
    assert cab.claim_battery("EV-0001") is True
    assert (cab.batteries_full, cab.batteries_charging) == (0, 1)
    cab.tick(600.0)
    assert (cab.batteries_full, cab.batteries_charging) == (1, 0)


def test_empty_cabinet_refuses_and_queues():
    cab = cabinet(batteries_full=0)
    assert cab.claim_battery("EV-0001") is False
    cab.enqueue("EV-0001")
    assert cab.queue_len() == 1


def test_half_charged_battery_is_not_handed_out_yet():
    cab = cabinet(batteries_full=1, charge_seconds=600.0)
    cab.claim_battery("EV-0001")
    cab.tick(300.0)
    assert (cab.batteries_full, cab.batteries_charging) == (0, 1)


def test_slots_empty_counts_slots_holding_no_battery():
    cab = cabinet(slots_total=4, batteries_full=2)
    assert cab.slots_empty() == 2
    cab.claim_battery("EV-0001")
    assert cab.slots_empty() == 2


def test_cabinet_never_holds_more_batteries_than_slots():
    with pytest.raises(ValueError, match="slots_total"):
        cabinet(slots_total=2, batteries_full=3)
