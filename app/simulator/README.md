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
| `SIM_SELF_DISPATCH` | `true` | Xe tự tìm trạm khi yếu pin. Xem mục dưới. |
| `SIM_SWAP_SECONDS` | `180` | Thời gian xe đứng ở tủ để đổi pin |
| `SIM_QUEUE_MAX` | `10000` | Trần hàng đợi gửi; đầy thì bỏ bản tin cũ nhất |
| `SIM_USE_GUI` | `false` | Mở `sumo-gui` thay vì chạy ngầm |

Số xe mỗi loại nằm ở khóa `fleet` trong `config.yaml`; thông số từng loại ở `vehicle_types.yaml`.

## Vùng bản đồ

Mạng đường cắt từ `hanoi-map/raw/hanoi.osm.pbf` theo khung `bbox` trong `config.yaml`, chỉ giữ
loại đường ô tô và xe máy đi được. Đổi `bbox` thì phải chạy lại `src/build_network.py`.

Số đo thật trên máy tám nhân, 30 GB RAM:

| Vùng | bbox | Nút / cạnh | File net | SUMO nạp | RAM |
|---|---|---|---|---|---|
| Lõi Hoàn Kiếm 4×4 km | `[105.83, 21.01, 105.87, 21.045]` | 5.992 / 7.229 | 15 MB | ~4 giây | ~0,3 GB |
| **Hà Nội mở rộng 31×28 km** (mặc định) | `[105.75, 20.90, 106.05, 21.15]` | 200.746 / 193.190 | 521 MB | ~3 phút | ~5 GB |
| Trọn địa giới Hà Nội 77×95 km | `[105.28, 20.53, 106.02, 21.39]` | 894.275 / 811.280 | 2,3 GB | **3 phút 12 giây** | **20,2 GB** |

Vùng mặc định có nội thành, Long Biên, Gia Lâm (Ocean Park), cầu Thanh Trì, Hà Đông. Lúc phát
triển nên tạm chuyển về lõi Hoàn Kiếm cho nhanh.

Trọn địa giới Hà Nội **dựng được** nhưng hầu như không dùng nổi: riêng việc SUMO mở file net đã
mất 3 phút 12 giây và 20,2 GB RAM, chạy kèm simulator thì máy 30 GB không còn đủ chỗ, và
`sumo-gui` gần như không mở nổi. Đây là giới hạn của SUMO với file net, không sửa bằng code được.

**Xe không ra khỏi khung bbox được.** Ngoài khung không có đường nên không có chỗ để đi. Xe sắp
hết tuyến sẽ được giao đích mới ngay trong vùng, nên không biến mất và toạ độ không nhảy —
nhưng cũng không bao giờ xuất hiện ở chỗ nằm ngoài khung.

## Xem bằng sumo-gui

```bash
SIM_USE_GUI=true PYTHONPATH=src ../.venv-linux/bin/python src/main.py --sink=stdout > /tmp/telemetry.ndjson
```

Cửa sổ tự chạy ngay (không phải bấm Run), tự chỉnh khung nhìn vừa trọn vùng mô phỏng, và vẽ
xe to hơn tỉ lệ thật — vẽ đúng tỉ lệ thì ở mức nhìn toàn thành phố mỗi chiếc chỉ còn chưa tới
một điểm ảnh. Mỗi trạm là một điểm trên bản đồ: **xanh** là còn chỗ, **đỏ** là kín trụ hoặc
đang có xe xếp hàng, nhãn ghi số trụ trống và số xe đang đợi.

Trên vùng rộng vẫn phải cuộn chuột phóng to mới thấy từng chiếc xe. Muốn nhìn cả đội xe chạy
cùng lúc thì tạm đổi `bbox` về lõi Hoàn Kiếm rồi dựng lại mạng đường.

Số liệu thì xem ở terminal: cứ mỗi `status_every` nhịp (mặc định 10) simulator in một dòng
kiểu `nhịp 120 | 150 xe: chạy 71, đứng 31, tới trạm 46, sạc 2 | CS-01 0/7 trụ trống, đợi 3`.
Trạm rảnh không được nêu tên, chỉ trạm đang dồn mới hiện.

## Chạy bằng Docker

Một container duy nhất, chỉ chứa simulator: SUMO và Python nằm trong ảnh, còn bản đồ thì
không. Service `simulator` nằm trong **profile `simulator`** nên `docker compose up -d`
thường ngày không động tới nó.

```bash
# cần app/hanoi-map/raw/hanoi.osm.pbf (nặng, không nằm trong git)
(cd app && docker compose --profile simulator up -d --build)
(cd app && docker compose logs -f simulator)
(cd app && docker compose stop simulator)

# chạy thử một lần rồi tự xóa container, in dữ liệu ra màn hình
(cd app && docker compose --profile simulator run --rm simulator --sink=stdout --steps=12)
```

Lần chạy **đầu tiên** container tự dựng mạng đường từ file `.pbf` rồi cất vào volume
`evfleet-simulatorbuild`; mất vài phút và máy phải còn trống RAM. Những lần sau thấy
`build/hanoi.net.xml` rồi thì chạy thẳng. Muốn dựng lại từ đầu thì xóa volume:
`docker volume rm evfleet-simulatorbuild`.

| Thứ | Số đo thật |
|---|---|
| Ảnh `evfleet/simulator:dev` | 1,37 GB |
| RAM lúc chạy (vùng Hà Nội mở rộng, 150 xe) | ~4,6 GB |
| CPU | ~14% một lõi |

Biến môi trường đáng sửa: `DE_GRPC_ADDR` (mặc định `host.docker.internal:50051`, trỏ về
máy chủ gRPC chạy ngoài Docker) và `SIM_STATUS_EVERY`. **Chưa có `SIM_BBOX`**, nên muốn đổi
vùng bản đồ trong Docker thì phải gắn thêm `config.yaml` của bạn vào
`/app/simulator/config.yaml`.

Trạm thì container đọc từ `build/stations.json` trong volume, giống lúc chạy ngoài Docker.
Chưa có file đó thì nó chạy không trạm và nói rõ trong log. Chép vào bằng
`docker cp simulator/build/stations.json evfleet-simulator:/app/simulator/build/stations.json`,
hoặc chạy `--snapshot-stations` khi backend đang bật.

`sumo-gui` **không** dùng được trong container (ảnh không có X11). Muốn nhìn thì chạy trực
tiếp trên máy như mục trên.

Ảnh dựng từ `ubuntu:resolute` chứ không phải `ubuntu:25.10`: hai tag đó khác apt suite, và
suite `questing` chỉ có SUMO 1.18 — thiếu `setMass`, simulator sẽ chết ngay khi khởi động.

## Hợp đồng với DE

`app/contracts/telemetry.proto`, package `evfleet.telemetry.v1`. Ba loại bản tin trong một
`TelemetryBatch`: `VehicleState`, `ChargingStationState`, `SwapCabinetState`. Sửa file đó thì
chạy lại `generate_proto.sh`.

## Ranh giới: xe chạy ở đây, quyết định điều phối ở ngoài

Simulator **điều khiển xe di chuyển**: SUMO lo đường đi, tốc độ, đèn, tắc; simulator lo pin, trạm,
tủ và việc xe ghé trạm. Nhưng thứ nó **phát đi** chỉ là trạng thái quan sát được — xe ở đâu, chạy
nhanh bao nhiêu, còn bao nhiêu pin, trạm còn mấy trụ trống, tủ còn mấy viên pin đầy. Nó không gửi
cảnh báo "xe này yếu pin", không gửi lệnh "đi trạm kia". Việc soi dữ liệu rồi điều phối là của bạn.

`self_dispatch` mặc định **bật**: xe yếu pin tự tìm trạm gần nhất còn chỗ, xếp hàng, sạc tới
`soc_target_pct` rồi chạy tiếp. Đó là hành vi của tài xế mô phỏng, nhờ nó mà số trụ trống và số
pin đầy mới nhúc nhích thật. Khi hệ thống của bạn tự điều xe thì đặt `self_dispatch: false`; lúc
đó xe cứ chạy tới cạn pin, trạm đứng yên, trừ khi bạn điều.

## Kiểm tra

```bash
cd app/simulator
../.venv-linux/bin/python -m pytest -q
../.venv-linux/bin/ruff check .
../.venv-linux/bin/mypy src --ignore-missing-imports --exclude 'src/proto'
PYTHONPATH=src ../.venv-linux/bin/lint-imports
```

Test cần SUMO sẽ tự bỏ qua khi chưa cài, giống cách test Testcontainers của backend bỏ qua khi
không có Docker. Test **không** dùng `build/hanoi.net.xml`: nó có bản đồ riêng 2×2 km ở
`build/test-net/`, dựng một lần ở lần chạy đầu (chừng 15 giây). Nhờ vậy cả bộ test vẫn xong
trong khoảng một phút dù vùng mô phỏng chính có to tới đâu.

## Ranh giới kiến trúc

`.importlinter` giữ bốn tầng: `domain` không biết SUMO, gRPC hay HTTP; không gói nào chạm Redis,
Kafka hay database. Nới hợp đồng ở đó là sai, sửa code mới đúng.
