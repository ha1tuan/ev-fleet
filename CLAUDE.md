# CLAUDE.md

> File tổng: phần chung cho cả repo. Trước khi sửa code trong một thư mục có `CLAUDE.md` riêng, đọc file đó. Nếu hai file khác nhau, file trong thư mục con đúng hơn.

## 1. Tổng quan

EV Fleet điều phối sạc và đổi pin cho đội xe điện: backend theo dõi xe và trạm, agent AI soạn đề xuất, người vận hành duyệt trên web.

| Thư mục | Vai trò | Công nghệ | Hướng dẫn |
|---|---|---|---|
| `app/backend/` | API và nghiệp vụ, **bản đang chạy** | Python, FastAPI, PostgreSQL, Redis | [app/backend/CLAUDE.md](app/backend/CLAUDE.md) |
| `app/backend-java/` | API và nghiệp vụ, **bản đích** (chưa tạo) | Java 21, Spring Boot, PostgreSQL, Redis | mục 3 |
| `app/front-end/` | Web điều hành | React, TypeScript, Vite, MapLibre | [app/front-end/CLAUDE.md](app/front-end/CLAUDE.md) |
| `app/agent/` | Chọn trạm, viết lý do cho đề xuất | Python, LangGraph | mục 3 |
| `app/hanoi-map/` | Nền bản đồ và tìm đường Hà Nội | TileServer GL, GraphHopper (Docker) | mục 4 |
| `app/db/` | Bảng, function, procedure | PostgreSQL | [app/backend/CLAUDE.md](app/backend/CLAUDE.md) |
| `app/contracts/` | `openapi.yaml`, hợp đồng API | OpenAPI 3.0 | |
| `docs/` | Thiết kế tổng thể, kiến trúc, hệ thiết kế | | [hld.md](docs/hld.md), [architect.md](docs/architect.md), [design-system.md](docs/design-system.md) |

Các đường dẫn `backend/`, `db/`, `contracts/`... viết trong tài liệu và comment đều tính từ `app/`. Riêng lệnh thì chạy từ thư mục gốc của repo.

**Hiện trạng:** backend Python có phần dùng chung, module trạm đọc và ghi, module kịch bản đọc và ghi (11 endpoint của `/scenarios` và `/scenario-events`), endpoint đọc danh mục và đọc xã, phường (`GET /wards`), tìm đường (`GET /routes`) — tổng 21 endpoint, chưa có đăng nhập. Agent là khung thư mục. Web có trang Tổng quan, Bản đồ, ba trang quản lý trạm và trang Kịch bản: trạm, kịch bản, phường và danh mục lấy từ API, còn xe, đề xuất và nhu cầu là dữ liệu mẫu. Số chỗ trống và đang sạc của trạm là **số mô phỏng**, luôn phải ghi rõ trên màn hình.

**Đang chuyển backend sang Java 21 + Spring Boot.** Bản Java chưa có dòng code nào. Chi tiết từng giai đoạn: mục 8 của [hld.md](docs/hld.md). Agent giữ nguyên Python + LangGraph. Web, database, Redis, GraphHopper, TileServer GL không đổi. Bộ mô phỏng GPS (Java + Eclipse SUMO, gửi GPS qua gRPC stream) do nhóm khác làm riêng, không nằm trong đợt này.

## 2. Quy ước chung

- **Ngôn ngữ:** tên trong code dùng tiếng Anh, comment và tài liệu dùng tiếng Việt.
- **Hợp đồng API:** `contracts/openapi.yaml` là nguồn chung của backend và web. Đổi API thì sửa file này trước.
- **JSON:** snake_case, thời gian RFC 3339 UTC, mét, giây, phần trăm pin (SoC) 0–100. Lỗi có dạng `{"error":{"code","message","request_id"}}`.
- **Cổng:** PostgreSQL trên máy 5432, Redis trong Docker 6379, TileServer GL 8081, GraphHopper 8989, web 5173, API Python 8000, API Java 8080.
- Khi tài liệu khác code, tin code và sửa lại tài liệu.

## 3. Backend, agent và bản Java

### Backend ↔ agent

Hai tiến trình riêng, chỉ trao đổi qua Redis Streams, không gọi HTTP và không import code của nhau. **Chưa có code:** bảng `outbox` và `processed_event` chưa tồn tại, contract message chưa chốt.

Luồng: backend ghi `alert.raised.v1` vào outbox **trong cùng transaction với dữ liệu nghiệp vụ** → stream `agent.requests` → agent gửi `proposal.drafted.v1` vào `agent.results` → backend kiểm tra rồi mới lưu proposal.

- Outbox có thể gửi trùng. Mọi nơi nhận phải chịu được trùng (`processed_event`, `alert_id` duy nhất).
- Mỗi message mang `message_id`, `schema_version`, `correlation_id`.
- Agent chỉ được chọn trạm có trong `options` của cảnh báo, nếu không backend từ chối. Agent **không ghi thẳng vào bảng nghiệp vụ**.
- Mỗi cảnh báo có tối đa một proposal. `alert_id` cũng là `thread_id` của LangGraph.
- Sự kiện xử lý lỗi 3 lần thì chuyển sang stream `.dead`.
- Trong agent, `orchestration` không import `consumer`, `infrastructure` và không dùng `redis` trực tiếp.

### Backend ↔ trạng thái xe

Backend **chỉ đọc** trạng thái xe và trạm từ Redis. Backend không mở cổng gRPC, không nhận và không lưu GPS thô. GPS đi: bộ mô phỏng → gRPC → DE → Kafka → Redis. Ba khối đó chưa có trong repo, tên key Redis chưa chốt.

### Bản Java

Giữ nguyên hành vi để web không phải sửa: đường dẫn, tên trường, kiểu, `null` và mảng rỗng, thời gian UTC dạng `...Z`, phân trang, dạng lỗi, transaction và khóa. Hai chỗ **cố ý khác** bản Python:

- Request sai → **422** `INVALID_REQUEST` (bản Python trả 400). Web rẽ nhánh theo `error.code`, không theo mã HTTP, nên không ảnh hưởng.
- Chạy ở cổng 8080, **dùng chung cache Redis** với bản Python.

Công nghệ: Maven Wrapper, Spring MVC, Bean Validation, Actuator, HikariCP, Spring JDBC (`JdbcClient`), `com.uber:h3`, ArchUnit, JUnit 5, Testcontainers. **Không JPA, không Hibernate, không Lombok.** Năm tầng `host`, `api`, `core.domain`, `core.application`, `core.infrastructure`; `core.domain` và `core.application` không import Spring.

## 4. Lệnh

Chạy từ thư mục gốc của repo, trong Bash. Trên Windows dùng Git Bash và thay `app/.venv/bin` bằng `app/.venv/Scripts`.

```bash
# môi trường Python cho backend và agent (pip 25.1 trở lên mới có --group)
python3 -m venv app/.venv && source app/.venv/bin/activate
python -m pip install -U pip
pip install -r app/requirements-dev.txt
pip install -e app/backend --group app/backend/pyproject.toml:dev

# kết nối PostgreSQL và Redis: chép mẫu (không ghi đè .env đang có) rồi sửa
cp -n app/.env.example app/.env

# Redis, bản đồ và tìm đường (project ev-fleet). PostgreSQL không chạy trong Docker.
(cd app && docker compose up -d)

# database: dùng PostgreSQL cài trên máy, phải có PostGIS. Chỉ làm một lần
set -a; source app/.env; set +a
# ${DATABASE_URL%/*}/postgres là cùng máy chủ nhưng nối vào database postgres
# Tên database có dấu gạch nên phải đặt trong dấu nháy kép ở mọi câu SQL
psql "${DATABASE_URL%/*}/postgres" -c "CREATE DATABASE \"ev-fleet-db\" TEMPLATE template0 ENCODING UTF8 LOCALE_PROVIDER icu ICU_LOCALE 'vi'"
bash app/db/init-local.sh
for f in app/db/seed/*.sql; do psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f "$f"; done

# API ở http://127.0.0.1:8000 (thêm --check để chỉ kiểm tra kết nối)
(cd app/backend && PYTHONPATH=src python -m host.main)

# web, cần DEV_API_TARGET trong app/front-end/.env.local thì mới có dữ liệu trạm
(cd app/front-end && npm install && npm run dev)

# agent (hiện chỉ in thông báo rồi thoát)
(cd app/agent && PYTHONPATH=src python src/main.py)
```

Backend bản Java (khung xong, đã chuyển **đủ 21/21 endpoint**: `/wards`, `/categories`, cả bảy endpoint của `/stations`, 11 endpoint của `/scenarios` và `/scenario-events`, `GET /routes`):

```bash
# API Java ở http://127.0.0.1:8080. Cần JDK 21; Maven tải sẵn bằng ./mvnw
(cd app/backend-java && ./mvnw spring-boot:run)

# chỉ kiểm tra cấu hình và kết nối database rồi thoát
(cd app/backend-java && ./mvnw spring-boot:run -Dspring-boot.run.arguments=--check)
```

**Kiểm tra trước khi hoàn thành task**, chạy phần đã sửa:

```bash
(cd app/backend && ruff check . && ruff format --check . && PYTHONPATH=src lint-imports && pytest)
(cd app/agent && PYTHONPATH=src lint-imports)
(cd app/front-end && npm run lint && npm run build && npx vitest run)
(cd app/backend-java && ./mvnw -B test)
```

Test tích hợp của bản Java dựng PostgreSQL + PostGIS thật bằng Testcontainers, nên cần Docker. Không có Docker thì những test đó bị bỏ qua, phần còn lại vẫn chạy.

`hanoi-map` cần `data/hanoi.mbtiles` và `raw/hanoi.osm.pbf`. Hai file này nặng nên không nằm trong git. Sửa `style.json` thì chạy `docker restart hanoi-tileserver`.

Database là PostgreSQL cài trên máy, không nằm trong Docker và không bị `docker compose down -v` xóa. `db/init-local.sh` áp mọi file trong `db/sql/` vào `DATABASE_URL`; file thêm về sau phải tự áp. PostgreSQL này phải có PostGIS (`postgresql-NN-postgis-3`), bản snap không thêm được PostGIS.

Redis chạy trong Docker (container `evfleet-redis`, volume `evfleet-redisdata`). Máy có sẵn `redis-server` của hệ thống thì phải tắt, nếu không cổng 6379 bị chiếm: `sudo systemctl disable --now redis-server`.

CI chạy trên GitHub Actions: [.github/workflows/ci.yml](.github/workflows/ci.yml), bốn job song song — Java (`./mvnw -B test`), dựng ảnh Docker của API Java, Python + agent (ruff, lint-imports, pytest trên PostgreSQL + PostGIS tạm do chính job dựng), web (lint, build, vitest). Không job nào chạm database trên máy.

API bản Java có [Dockerfile](app/backend-java/Dockerfile) và service `api-java` trong `app/docker-compose.yml`, nằm trong **profile `api`** nên `docker compose up -d` không khởi động nó:

```bash
# cần DATABASE_URL_DOCKER trong app/.env: giống DATABASE_URL nhưng trỏ host.docker.internal
(cd app && docker compose --profile api up -d --build)
```

Chưa có: Dockerfile cho backend Python và agent.

## 5. Ranh giới

**Luôn làm**
- Thêm test cho nhánh lỗi, không chỉ nhánh thành công.

**Hỏi trước**
- Sửa `contracts/openapi.yaml`, `db/schema.sql`, thêm file vào `db/sql/`, tên hoặc cấu trúc sự kiện `*.v1`.
- Sửa code web (`app/front-end/`) trong lúc chuyển backend.
- Sửa phần xác thực.
- Sửa quy tắc kiến trúc: bảng `ALLOWED`, các file `.importlinter`, test ArchUnit.
- Thêm hoặc nâng dependency, kể cả thư viện Java ngoài danh sách ở mục 3.

**Không bao giờ**
- Commit secret, chuỗi kết nối thật, `.env` hoặc `.venv/`.
- Xóa hoặc sửa `app/backend/` (bản Python) khi bản Java chưa khớp hết và chủ dự án chưa đồng ý.
- `git push` hoặc merge nhánh chuyển sang Java khi chưa được yêu cầu.
- Chạy test vào database có dữ liệu cần giữ.
- Nới quy tắc kiến trúc, bỏ qua hoặc xóa test để qua kiểm tra.
- Chạy `git push --force`, `git reset --hard`, `git clean -fd` khi chưa được yêu cầu.

## 6. Tham khảo

Ngoài repo (bản nháp, cần quyền xem): [Thiết kế mã nguồn](https://claude.ai/artifact/RFpjdzQANgEocu6ZwZGH8D), [Schema API](https://claude.ai/artifact/USX527JRQAb9qqXDed6bU2), [Kiến trúc từng FR](https://claude.ai/artifact/5cuXu8zRwQPf71aR9q9exz). Bản thiết kế mã nguồn viết cho Go: lấy phần kiến trúc và nghiệp vụ, bỏ phần công cụ Go.
