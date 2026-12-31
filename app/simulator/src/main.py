"""Chạy simulator: SUMO sinh xe, mỗi nhịp phát một gói bản tin.

    python src/main.py --sink=stdout     # xem dữ liệu, không cần DE
    python src/main.py --sink=grpc       # gửi sang DE
"""

from __future__ import annotations

import argparse
import logging
import sys
import time
from pathlib import Path

from config.settings import Settings, load_settings
from config.stations_snapshot import load_snapshot
from domain.events import SimulationRules
from domain.simulation import Simulation
from domain.status import status_line
from domain.vehicle_types import load_vehicle_types
from sumo.runner import SumoClosedError, SumoRunner
from transport.ndjson_sink import NdjsonSink
from transport.sink import Sink

SIMULATOR_DIR = Path(__file__).resolve().parents[1]
NET_FILE = SIMULATOR_DIR / "build" / "hanoi.net.xml"
SNAPSHOT_FILE = SIMULATOR_DIR / "build" / "stations.json"
VEHICLE_TYPES_FILE = SIMULATOR_DIR / "vehicle_types.yaml"

log = logging.getLogger("simulator")


def rules_from(settings: Settings) -> SimulationRules:
    """Cấu hình → luật thuần cho tầng domain, để domain không phải biết tới config."""
    return SimulationRules(
        tick_seconds=settings.tick_seconds,
        soc_low_pct=settings.soc_low_pct,
        soc_target_pct=settings.soc_target_pct,
        self_dispatch=settings.self_dispatch,
        swap_seconds=settings.swap_seconds,
        charge_speedup=settings.charge_speedup,
        to_station_timeout_seconds=settings.to_station_timeout_seconds,
        schema_version=settings.schema_version,
    )


def make_sink(kind: str, settings: Settings) -> Sink:
    if kind == "stdout":
        return NdjsonSink(sys.stdout)

    from transport.grpc_sink import GrpcSink  # noqa: PLC0415

    return GrpcSink(settings.de_grpc_addr, queue_max=settings.queue_max)


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Simulator SUMO phát dữ liệu xe, trạm sạc, tủ đổi pin")
    parser.add_argument("--sink", choices=("stdout", "grpc"), default="stdout", help="nơi gửi bản tin")
    parser.add_argument("--steps", type=int, default=0, help="chạy bấy nhiêu nhịp rồi dừng, 0 là chạy mãi")
    parser.add_argument("--refresh-stations", action="store_true", help="chụp lại danh sách trạm từ backend rồi thoát")
    parser.add_argument("--config", type=Path, default=None, help="đường dẫn config.yaml")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s", stream=sys.stderr)
    args = parse_args(argv)
    settings = load_settings(args.config)

    if args.refresh_stations:
        from config.stations_snapshot import fetch_stations, save_snapshot  # noqa: PLC0415

        rows = fetch_stations(settings.be_base_url)
        save_snapshot(SNAPSHOT_FILE, rows)
        stations, cabinets = load_snapshot(SNAPSHOT_FILE)
        log.info("Đã chụp %d trạm sạc và %d tủ đổi pin vào %s", len(stations), len(cabinets), SNAPSHOT_FILE)
        return 0

    if not NET_FILE.exists():
        log.error("Chưa có %s. Chạy: python src/build_network.py", NET_FILE)
        return 1

    stations, cabinets = load_snapshot(SNAPSHOT_FILE)
    if not stations and not cabinets:
        log.warning("Chưa có %s, chạy không trạm. Chụp bằng: python src/main.py --refresh-stations", SNAPSHOT_FILE)

    runner = SumoRunner(settings, load_vehicle_types(VEHICLE_TYPES_FILE), NET_FILE)
    sink = make_sink(args.sink, settings)
    simulation = Simulation(runner, stations, cabinets, rules_from(settings))

    runner.start()
    if settings.use_gui:
        places: list[tuple[str, float, float]] = [(p.station_id, p.lat, p.lng) for p in stations]
        places += [(c.station_id, c.lat, c.lng) for c in cabinets]
        runner.draw_stations(places)
    log.info("Chạy: %d trạm sạc, %d tủ đổi pin, nhịp %.1fs, gửi tới %s",
             len(stations), len(cabinets), settings.tick_seconds, args.sink)
    ticks = 0
    try:
        while args.steps == 0 or ticks < args.steps:
            started = time.monotonic()
            batch = simulation.tick()
            sink.send(batch)
            ticks += 1
            if settings.use_gui:
                runner.update_markers(batch.samples)
            if settings.status_every and ticks % settings.status_every == 0:
                log.info("%s | %s", status_line(ticks, batch.samples), sink.stats())
            if args.steps == 0:
                time.sleep(max(0.0, settings.tick_seconds - (time.monotonic() - started)))
    except KeyboardInterrupt:
        log.info("Dừng theo yêu cầu, đã chạy %d nhịp", ticks)
    except SumoClosedError:
        log.info("Cửa sổ SUMO đã đóng, dừng mô phỏng sau %d nhịp", ticks)
    finally:
        sink.close()
        runner.close()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
