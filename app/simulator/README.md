# Simulator

Chạy SUMO mô phỏng đội xe điện ở Hà Nội, phát trạng thái xe, trạm sạc và tủ đổi pin sang DE
qua gRPC. Dữ liệu đi **một chiều**: simulator không nhận lệnh từ ai.

```
  SUMO ←TraCI→ app/simulator ──gRPC──▶  DE  ──▶ (phần của nhóm DE)
                     │
                     └── --sink=stdout: in NDJSON, xem được khi chưa có DE
```

## Cài một lần

```bash
# SUMO và traci
sudo apt install -y sumo sumo-tools

# môi trường Python (venv riêng cho Linux; app/.venv trong repo là venv Windows)
python3 -m venv app/.venv-linux
app/.venv-linux/bin/pip install -r app/requirements-dev.txt

# mã từ hợp đồng .proto
(cd app/simulator && bash generate_proto.sh)

# mạng đường SUMO, cắt từ app/hanoi-map/raw/hanoi.osm.pbf. Mất chừng 15 giây.
(cd app/simulator && PYTHONPATH=src ../.venv-linux/bin/python src/build_network.py)
```

## Chạy

```bash
cd app/simulator

# xem dữ liệu, không cần DE
PYTHONPATH=src ../.venv-linux/bin/python src/main.py --sink=stdout

# gửi sang DE
PYTHONPATH=src ../.venv-linux/bin/python src/main.py --sink=grpc

# chụp lại danh sách trạm từ backend rồi thoát (cần backend đang chạy)
PYTHONPATH=src ../.venv-linux/bin/python src/main.py --refresh-stations

# chạy đúng N nhịp rồi dừng, tiện khi thử
PYTHONPATH=src ../.venv-linux/bin/python src/main.py --sink=stdout --steps=60
```

Chưa chụp trạm thì simulator vẫn chạy, chỉ không có bản tin trạm sạc và tủ đổi pin.

## Cấu hình

Sửa `config.yaml`, hoặc đè bằng biến môi trường:

| Biến | Mặc định | Nghĩa |
|---|---|---|
| `DE_GRPC_ADDR` | `127.0.0.1:50051` | Địa chỉ DE. Đổi sang DE thật chỉ cần sửa cái này. |
| `BE_BASE_URL` | `http://127.0.0.1:8080` | Backend, để chụp danh sách trạm |
| `SIM_TICK_SECONDS` | `1.0` | Nhịp phát, một gói cho cả đội |
| `SIM_SOC_LOW_PCT` | `20` | Dưới ngưỡng này coi là yếu pin |
| `SIM_SOC_TARGET_PCT` | `80` | Sạc tới ngưỡng này thì đi tiếp |
| `SIM_SELF_DISPATCH` | `true` | Xe tự tìm trạm khi yếu pin |
| `SIM_SWAP_SECONDS` | `180` | Thời gian xe đứng ở tủ để đổi pin |
| `SIM_QUEUE_MAX` | `10000` | Trần hàng đợi gửi; đầy thì bỏ bản tin cũ nhất |
| `SIM_USE_GUI` | `false` | Mở `sumo-gui` thay vì chạy ngầm |

Số xe mỗi loại nằm ở khóa `fleet` trong `config.yaml`; thông số từng loại ở `vehicle_types.yaml`.

## Hợp đồng với DE

`app/contracts/telemetry.proto`, package `evfleet.telemetry.v1`. Ba loại bản tin trong một
`TelemetryBatch`: `VehicleState`, `ChargingStationState`, `SwapCabinetState`. Sửa file đó thì
chạy lại `generate_proto.sh`.

## Luật tự đi sạc

Backend chưa biết điều phối, nên simulator tự cho xe yếu pin đi tìm trạm gần nhất còn chỗ, xếp
hàng, sạc hoặc đổi pin rồi chạy tiếp. Nhờ vậy trạm và tủ pin mới đầy vơi thật. Khi backend điều
phối được thì tắt bằng `self_dispatch: false`.

## Kiểm tra

```bash
cd app/simulator
../.venv-linux/bin/python -m pytest -q
../.venv-linux/bin/ruff check .
../.venv-linux/bin/mypy src --ignore-missing-imports --exclude 'src/proto'
PYTHONPATH=src ../.venv-linux/bin/lint-imports
```

Test cần SUMO và cần `build/hanoi.net.xml` sẽ tự bỏ qua khi chưa có, giống cách test
Testcontainers của backend bỏ qua khi không có Docker.

## Ranh giới

`.importlinter` giữ bốn tầng: `domain` không biết SUMO, gRPC hay HTTP; không gói nào chạm Redis,
Kafka hay database. Nới hợp đồng ở đó là sai, sửa code mới đúng.
