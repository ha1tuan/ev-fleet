# EV Fleet AI Ops

Điều phối **sạc** và **đổi pin** cho đội xe điện ở Hà Nội. Backend theo dõi xe và trạm rồi sinh cảnh báo, agent AI soạn đề xuất, người vận hành duyệt trên web. Hệ thống **không tự thực thi** — mọi quyết định do người bấm.

> Quy ước viết code: [CLAUDE.md](CLAUDE.md) · Thiết kế tổng thể và hiện trạng: [docs/hld.md](docs/hld.md) · Chiều phụ thuộc: [docs/architect.md](docs/architect.md) · Giao diện: [docs/design-system.md](docs/design-system.md)

## Các khối

| Thư mục | Vai trò | Công nghệ |
|---|---|---|
| `app/back-end/` | API và nghiệp vụ — 21 endpoint | Java 21, Spring Boot |
| `app/front-end/` | Web điều hành | React 19, TypeScript, Vite, MapLibre |
| `app/agent/` | Chọn trạm, viết lý do cho đề xuất | Python, LangGraph |
| `app/db/` | Bảng, function, procedure | PostgreSQL + PostGIS |
| `app/contracts/` | `openapi.yaml`, hợp đồng chung của backend và web | OpenAPI 3.0 |
| `app/hanoi-map/` | Nền bản đồ và tìm đường | TileServer GL, GraphHopper |

Dữ liệu đi qua **function và procedure của PostgreSQL**, không dùng ORM và không sinh migration từ code.

## Hiện trạng

**Đã chạy được:** 21 endpoint REST (`/stations` 6, `/scenarios` 6, `/scenario-events` 5, `/wards`, `/categories`, `/routes`, ô vector bản đồ), 575 hàm test. Web có trang Tổng quan, Bản đồ, ba trang quản lý trạm và trang Kịch bản.

**Chưa có:** đăng nhập, giữ chỗ, cảnh báo và đề xuất (agent mới là khung thư mục), Dockerfile cho agent.

**Vừa xong:** chuyển backend API từ Python (FastAPI) sang **Java 21 + Spring Boot**, đủ 21/21 endpoint, đối chiếu trực tiếp hai bản 264 request không còn lệch thật nào. Bản Python (`app/backend/`) đã xóa — commit cuối còn nó là `c0568bc`. Agent giữ nguyên Python. Tiến độ từng giai đoạn: [mục 8 của hld.md](docs/hld.md).

**Sẽ thêm (nhóm khác làm riêng):** bộ mô phỏng GPS bằng Java + Eclipse SUMO, gửi GPS qua gRPC stream vào Kafka rồi vào Redis. Backend **chỉ đọc** trạng thái xe từ Redis, không nhận và không lưu GPS thô.

> Số chỗ trống và số đang sạc của trạm hiện là **số mô phỏng**, đổi mỗi 10 phút. Màn hình nào hiện số này phải ghi rõ.

## Chạy thử

Cần: JDK 21, PostgreSQL cài trên máy **có PostGIS** (bản snap không thêm được PostGIS), Docker, Node ≥ 22.22. Agent cần thêm Python ≥ 3.13. Chạy từ thư mục gốc repo, trong Bash; trên Windows dùng Git Bash và thay `app/.venv/bin` bằng `app/.venv/Scripts`.

```bash
# 1. môi trường Python cho agent
python3 -m venv app/.venv && source app/.venv/bin/activate
python -m pip install -U pip
pip install -r app/requirements-dev.txt

# 2. cấu hình
cp -n app/.env.example app/.env     # rồi sửa DATABASE_URL, REDIS_URL

# 3. Redis, bản đồ, tìm đường (PostgreSQL KHÔNG chạy trong Docker)
(cd app && docker compose up -d)

# 4. database, chỉ làm một lần
set -a; source app/.env; set +a
psql "${DATABASE_URL%/*}/postgres" -c "CREATE DATABASE \"ev-fleet-db\" TEMPLATE template0 ENCODING UTF8 LOCALE_PROVIDER icu ICU_LOCALE 'vi'"
bash app/db/init-local.sh
for f in app/db/seed/*.sql; do psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f "$f"; done

# 5. API ở http://127.0.0.1:8080  (thêm -Dspring-boot.run.arguments=--check để chỉ kiểm tra kết nối)
(cd app/back-end && ./mvnw spring-boot:run)

# 6. web ở http://127.0.0.1:5173, cần DEV_API_TARGET trong app/front-end/.env.local
(cd app/front-end && npm install && npm run dev)
```

Locale ICU `vi` là bắt buộc: locale `C` làm hỏng tìm kiếm tiếng Việt bằng `ILIKE`.

Hai file bản đồ nặng nên không nằm trong git: `app/hanoi-map/data/hanoi.mbtiles` và `app/hanoi-map/raw/hanoi.osm.pbf`.

Máy có sẵn `redis-server` của hệ thống thì phải tắt, nếu không cổng 6379 bị chiếm:
`sudo systemctl disable --now redis-server`.

## Kiểm tra trước khi hoàn thành việc

```bash
(cd app/back-end && ./mvnw -B test)
(cd app/agent && PYTHONPATH=src lint-imports)
(cd app/front-end && npm run lint && npm run build && npx vitest run)
```

Cùng bộ lệnh này chạy tự động trên GitHub Actions: [.github/workflows/ci.yml](.github/workflows/ci.yml),
bốn job song song: backend, ảnh Docker của API, agent và web.

## Chạy API trong Docker

Không bắt buộc: lúc phát triển dùng `./mvnw spring-boot:run` cho nhanh. Chạy bằng Docker thì
thêm `DATABASE_URL_DOCKER` vào `app/.env` (xem `.env.example`, chỉ khác `DATABASE_URL` ở chỗ
trỏ `host.docker.internal` thay cho `127.0.0.1`) rồi:

```bash
(cd app && docker compose --profile api up -d --build)
curl http://127.0.0.1:8080/actuator/health/readiness
```

PostgreSQL trên máy phải cho phép kết nối từ mạng Docker (`listen_addresses` trong
`postgresql.conf` và một dòng cho dải `172.17.0.0/16` trong `pg_hba.conf`). Bản cài mặc định chỉ
nghe `127.0.0.1`, khi đó container báo `Connection refused` còn `/actuator/health/readiness` đỏ.

## Cổng

| Dịch vụ | Cổng | Chạy ở đâu |
|---|---|---|
| PostgreSQL + PostGIS | 5432 | trên máy |
| Redis | 6379 | Docker `evfleet-redis` |
| TileServer GL | 8081 | Docker `hanoi-tileserver` |
| GraphHopper | 8989 | Docker `hanoi-graphhopper` |
| API | 8080 | trên máy, hoặc Docker `evfleet-api` (`--profile api`) |
| Web (Vite dev) | 5173 | trên máy |
