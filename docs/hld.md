# Thiết kế tổng thể (HLD) và công nghệ

> Tài liệu mức cao: hệ thống gồm những khối nào, dữ liệu chạy ra sao, dùng công nghệ gì.
> Quy ước viết code từng phần nằm ở [CLAUDE.md gốc](../CLAUDE.md), [app/backend/CLAUDE.md](../app/backend/CLAUDE.md),
> [app/front-end/CLAUDE.md](../app/front-end/CLAUDE.md). Chi tiết chiều phụ thuộc trong [architect.md](architect.md).
> Màu sắc và thành phần giao diện trong [design-system.md](design-system.md).

## 1. Mục tiêu và phạm vi

EV Fleet điều phối **sạc** và **đổi pin** cho đội xe điện ở Hà Nội.

- Backend theo dõi xe, trạm, trụ sạc, tủ pin và sinh **cảnh báo** khi xe sắp hết pin hoặc trạm quá tải.
- Agent AI nhận cảnh báo, chọn trạm trong danh sách ứng viên và viết **lý do** cho đề xuất.
- Người vận hành xem đề xuất trên web rồi **duyệt hoặc từ chối**. Hệ thống không tự thực thi.
- Nhân viên phân tích xem dự báo nhu cầu, đánh giá trạm, đề xuất mở trạm mới.

**Ngoài phạm vi repo này:** app tài xế, hệ thống thanh toán, dữ liệu telemetry thật từ xe
(hiện số chỗ trống và số đang sạc là **số mô phỏng**).

**Ràng buộc nền tảng**
- Người dùng là nhân viên vận hành, dùng máy tính, giao diện tiếng Việt, múi giờ `Asia/Ho_Chi_Minh`.
- Quy mô một thành phố: hàng nghìn trạm (hiện có 8555 trạm seed), hàng nghìn xe. Không phải bài toán đa vùng.
- Chạy được trên một máy dev: PostgreSQL cài sẵn trên máy, các dịch vụ còn lại trong Docker.

## 2. Bối cảnh

```
         người vận hành / DA
                 │ trình duyệt
                 ▼
        ┌──────────────────┐        ô vector, style.json
        │  Web điều hành   │◀──────────────── TileServer GL (8081)
        │  React + Vite    │                        ▲ hanoi.mbtiles
        └────────┬─────────┘                        │
                 │ HTTPS /api/v1 (JSON snake_case)  │
                 ▼                                  │
        ┌──────────────────┐   tìm đường    ┌───────┴────────┐
        │  Backend API     │  GET /routes   │  GraphHopper   │
        │  FastAPI         │───────────────▶│  (8989)        │
        └───┬───────────┬──┘                └────────────────┘
            │           │ Redis Streams
   function │           │ agent.requests / agent.results
 & procedure│           ▼
            │      ┌──────────────────┐
            │      │  Agent AI        │
            │      │  LangGraph       │
            │      └────────┬─────────┘
            ▼               │ checkpoint (thread_id = alert_id)
   ┌──────────────────┐     │
   │  PostgreSQL      │◀────┘
   │  + PostGIS       │           ┌──────────┐
   └──────────────────┘           │  Redis   │ cache + stream
                                  └──────────┘
```

**Backend API đang chuyển sang Java 21 + Spring Boot** (`app/backend-java/`). Sơ đồ trên vẽ **bản đang chạy**:
cho tới khi bản Java khớp hết 21 endpoint và được duyệt, FastAPI vẫn là bản phục vụ web. Xem mục 7 và 8.

### 2.1 Khối sắp thêm (chưa có dòng code nào trong repo)

```
   ┌────────────────────┐  GPS qua gRPC stream   ┌──────────┐      ┌──────────┐
   │  Mô phỏng GPS      │───────────────────────▶│   DE     │─────▶│  Kafka   │
   │  Java + SUMO       │                        │ cổng gRPC│      └────┬─────┘
   └────────────────────┘                        └──────────┘           │
                                                                        ▼
                                         Backend CHỈ ĐỌC        ┌──────────────┐
                                     trạng thái xe và trạm ◀────│    Redis     │
                                     (không nhận, không lưu     └──────────────┘
                                      GPS thô)
```

Ba khối `Mô phỏng GPS`, `DE`, `Kafka` **chưa tồn tại**: không có trong `app/docker-compose.yml`, không có
thư mục, không có contract. Phần mô phỏng GPS do nhóm khác làm riêng, không nằm trong đợt chuyển backend này.
Tên key Redis và dạng dữ liệu mà backend đọc **chưa chốt** — phải có trước khi làm giai đoạn nối agent.

## 3. Các khối chính

| Khối | Thư mục | Trách nhiệm | Không làm |
|---|---|---|---|
| Web điều hành | `app/front-end/` | Hiển thị trạm, xe, đề xuất; thao tác duyệt/từ chối; quản lý trạm | Không chứa nghiệp vụ tính toán, không gọi database |
| Backend API | `app/backend/` (Python, đang chạy)<br>`app/backend-java/` (Java, đang chuyển) | Hợp đồng API, quy tắc nghiệp vụ, sinh cảnh báo, lưu proposal | Không gọi LLM, không chứa logic chọn trạm của agent, **không nhận và không lưu GPS thô** |
| Agent AI | `app/agent/` | Chọn trạm trong `options` của cảnh báo, viết lý do | Không gọi API backend, không ghi database nghiệp vụ |
| Database | `app/db/` | Bảng, function, procedure; nguồn duy nhất của cấu trúc dữ liệu | Không chứa quy tắc nghiệp vụ (nằm ở `domain`) |
| Bản đồ Hà Nội | `app/hanoi-map/` | Nền bản đồ vector, tìm đường | |
| Hợp đồng | `app/contracts/openapi.yaml` | Nguồn chung của backend và web | |

### 3.1 Backend — Clean Architecture

Bốn tầng, phụ thuộc chỉ đi vào trong: `host` → `api`, `infrastructure` → `application` → `domain`.
`api` và `infrastructure` không biết nhau, chỉ gặp qua interface khai báo ở `application`
(`ports_in` cho chiều vào, `ports_out` cho chiều ra). `host` là nơi duy nhất nối dây (DI viết tay).

Bản Java giữ nguyên bốn tầng đó: `host`, `api`, `core.domain`, `core.application`, `core.infrastructure`.
Thêm một ràng buộc mà bản Python không cần: **`core.domain` và `core.application` không được import Spring**,
kiểm bằng một test ArchUnit. DI vẫn khai báo tường minh trong `host`, không rải `@Component` khắp nơi.

Chia theo **module nghiệp vụ**, cùng một tên ở mọi tầng:
`category h3grid hitl routing demand station dispatch scorecard planning scenario`.
Module gọi nhau chỉ qua `infrastructure/gateway/<module>`, và cặp module đó phải có trong bảng `ALLOWED`
của `tests/test_arch.py`. `import-linter` kiểm tra chiều phụ thuộc trong CI cục bộ.

**Database first.** Mọi truy cập dữ liệu đi qua function hoặc procedure của PostgreSQL;
repository chỉ khai báo tên routine, không viết câu SQL. Use case mở transaction (`Transactor.in_tx()`),
routine không tự `COMMIT`.

### 3.2 Agent AI — LangGraph

Tiến trình riêng, ba tầng: `consumer` (đọc stream) → `orchestration` (graph, node, state, session) →
`infrastructure`. `orchestration` không được import `consumer`, `infrastructure`, và không dùng `redis`
trực tiếp — để phần suy luận test được mà không cần hạ tầng. Mỗi cảnh báo là một `thread_id` của LangGraph,
checkpoint lưu trong PostgreSQL (`langgraph-checkpoint-postgres`).

### 3.3 Web — feature-sliced

`app/` (router, layout, menu, token) → `features/<tên>/{components,api,model}` → `shared/{ui,api,lib,map}`,
không đi ngược. Mỗi feature chỉ lộ ra ngoài qua `index.ts`. Dữ liệu đầu trang lấy trong `loader` của
React Router (data mode), không dùng `useEffect`; loader trả promise để trang hiện ngay và chỉ khung lỗi
hiện `LoadError`. Bộ lọc và mục đang chọn nằm trên URL để gửi link được.

## 4. Luồng chính

### 4.1 Đọc dữ liệu (hiện đã chạy)

```
Trình duyệt → proxy Vite → FastAPI router → mapper → use case (service)
   → cache Redis (hit: trả luôn) → repository → FUNCTION trong PostgreSQL → DTO → response
```

Danh sách luôn phân trang (`page`, `page_size` mặc định 20, tối đa 100). Trạm trên bản đồ không tải hết
về trình duyệt mà đi qua ô vector `GET /stations/tiles/{z}/{x}/{y}`, backend gom cụm sẵn.

### 4.2 Cảnh báo → đề xuất → quyết định (thiết kế, chưa nối đủ)

```
1. Backend phát hiện xe pin thấp / trạm quá tải
   → ghi alert + bản ghi outbox alert.raised.v1 trong CÙNG một transaction
2. Tiến trình đẩy outbox → Redis Stream agent.requests
3. Agent đọc stream, chạy graph, chọn trạm trong options của cảnh báo
   → ghi proposal.drafted.v1 vào Redis Stream agent.results
4. Backend đọc agent.results, kiểm tra trạm có trong options, lưu proposal
5. Người vận hành duyệt hoặc từ chối trên web
   → reserve / redirect / battery_transfer: thực thi ngay
   → planning / scenario: chỉ ghi nhận quyết định
```

**Vì sao outbox + stream, không gọi HTTP:** sự kiện và dữ liệu nghiệp vụ cùng một transaction nên
không mất; agent chết thì sự kiện nằm lại trong stream; hai bên nâng cấp độc lập.

**Giá phải trả:** outbox có thể gửi trùng. Mọi nơi nhận phải chịu được trùng (bảng `processed_event`,
`alert_id` duy nhất, mỗi cảnh báo tối đa một proposal). Sự kiện lỗi 3 lần chuyển sang stream `.dead`.

### 4.3 Giữ chỗ — **chưa làm, mới là thiết kế**

Chưa có bảng `reservation`, chưa có endpoint `POST /reservations`, chưa có procedure nào.
**Không nằm trong đợt chuyển sang Java này.** Khi làm thì theo thiết kế: hạn 15 phút, mỗi `unit_id` chỉ có
một giữ chỗ `active`, chọn chỗ bằng `FOR UPDATE SKIP LOCKED`, hết chỗ trả 409 `SLOT_UNAVAILABLE`,
`POST /reservations` cần header `Idempotency-Key`, không cache giữ chỗ và số chỗ trống.

## 5. Dữ liệu

Schema `core`, PostgreSQL có PostGIS cho tọa độ và truy vấn theo ô bản đồ.

| Nhóm | Bảng |
|---|---|
| Hạ tầng | `station`, `charger`, `charger_port`, `swap_cabinet`, `battery_slot`, `battery` |
| Xe | `vehicle`, `vehicle_model` |
| Lịch sử dùng | `charging_session`, `swap_session` |
| Trạng thái thiết bị | `charger_status_history`, `port_status_history`, `cabinet_status_history` |
| Không gian, quy hoạch | `admin_boundary`, `candidate_site` |
| Danh mục dùng chung | `category_group`, `category` |
| Hạ tầng kỹ thuật | `schema_migrations`. Bảng `outbox` và `processed_event` **chưa có**, sẽ thêm khi làm phần nối agent |

**Thay đổi cấu trúc:** mỗi thay đổi một file `db/sql/NNNN_<mô_tả>.sql`, chạy trong một transaction và
ghi số của mình vào `schema_migrations` nên chạy lại lần hai không đổi gì. `db/schema.sql` là ảnh chụp
mới nhất để tạo database mới. Không sinh migration từ code Python, không chạy DDL trong ứng dụng.

**Số mô phỏng:** `station_port_busy` tính từng cổng theo giờ, `station_counts` cộng theo trạm. Số đổi mỗi
10 phút, không lưu vào bảng nào, và màn hình nào hiện số này phải ghi rõ "Số mô phỏng". Có dữ liệu thật
thì thay hai function này và bỏ trường `simulated`.

## 6. Phần cắt ngang

| Mối quan tâm | Cách làm |
|---|---|
| Hợp đồng API | `contracts/openapi.yaml` là nguồn chung; model Pydantic sinh bằng `datamodel-codegen`, không sửa tay. Có test so class request với file hợp đồng |
| Dạng JSON | snake_case, thời gian RFC 3339 UTC, mét, giây, SoC 0–100, `_pct` 0–100 và `_ratio` 0–1 |
| Lỗi | `{"error":{"code","message","request_id"}}`. Sai định dạng → `INVALID_REQUEST`: bản Python trả **400**, bản Java trả **422** (quyết định của chủ dự án); lỗi không khai báo → 500 `INTERNAL`, chi tiết chỉ vào log. Client rẽ nhánh theo `code`, **không theo `message` và không theo mã HTTP** — `shared/api/errors.ts` của web không so mã HTTP với số nào, nên chênh lệch 400/422 không ảnh hưởng web |
| Cache | Tắt mặc định; bật bằng `cache_namespace` + `cache_ttl_s` ở service, áp cho danh sách và chi tiết. `CACHE_BACKEND=memory` khi chạy một tiến trình, `redis` khi nhiều tiến trình. Redis lỗi thì đọc thẳng database |
| Log, truy vết | `logging` chuẩn, luôn kèm `request_id` từ `RequestIdMiddleware` |
| Giám sát | **Chưa có.** `prometheus-client` nằm trong `requirements.txt` nhưng không file nào import. Bản Java sẽ dùng Spring Boot Actuator cho `health` và `readiness` |
| Cấu hình | `app/.env`, đọc một lần qua `load_settings()` trong `host/settings.py`; không gọi `os.environ` ở nơi khác |
| Xác thực | **Chưa có.** API chỉ nghe ở `127.0.0.1`. `host/settings.py` chỉ có 4 biến (`DATABASE_URL`, `CACHE_BACKEND`, `REDIS_URL`, `GRAPHHOPPER_URL`) — **không có `API_TOKENS`**; `DEV_API_TOKEN` chỉ là header mà proxy Vite gắn thêm. Cách đăng nhập thật chưa chốt |
| Truy cập chéo | Backend không bật CORS; web dev đi qua proxy của Vite |

## 7. Công nghệ

### Backend API — bản Python (đang chạy, sẽ xóa sau khi bản Java khớp hết)

| Việc | Công nghệ | Phiên bản | Vì sao |
|---|---|---|---|
| Ngôn ngữ | Python | ≥ 3.13 | Cùng ngôn ngữ với agent, dùng chung môi trường ảo |
| Web framework | FastAPI | 0.168.4 | Sinh OpenAPI, validate bằng Pydantic, async sẵn |
| Server | uvicorn | 0.58.0 | |
| Driver DB | psycopg 3 (async) + psycopg-pool | 3.3.10 / 3.3.4 | Async thật, gọi routine trực tiếp; **không dùng ORM** |
| Cache, stream | redis-py | 8.2.1 | |
| Lưới ô | h3 | 4.5.1 | Database không có extension H3 nên tính ở Python |
| HTTP client | httpx | 0.29.0 | Gọi GraphHopper |
| Kiểm tra | ruff, import-linter, pytest | 0.17.8 / 2.18 / 9.2.0 | Lint, chặn vi phạm chiều phụ thuộc, test |
| Sinh model | datamodel-code-generator | 0.116.0 | Từ `openapi.yaml` ra `api/apigen/models.py` |

`requirements.txt` **thiếu `redis`** dù backend dùng thật (khai trong `app/backend/pyproject.toml`).
File này trộn dependency của API và của agent; khi xóa API Python phải tách ra.

### Backend API — bản Java (đích)

| Việc | Công nghệ | Ghi chú |
|---|---|---|
| Ngôn ngữ | Java 21 | |
| Build | Maven Wrapper (`mvnw`) | Không bắt máy cài Maven |
| Web framework | Spring MVC | Không WebFlux |
| Validate | Bean Validation | Request sai → 422 `INVALID_REQUEST` |
| Sức khỏe tiến trình | Spring Boot Actuator | |
| Pool kết nối | HikariCP | Mỗi kết nối phải `SET TIME ZONE 'UTC'` |
| Truy cập DB | Spring JDBC (`JdbcClient`) | Gọi thẳng function và procedure. **Không JPA, không Hibernate** |
| Lưới ô | `com.uber:h3` | Database không có extension H3 |
| Kiểm chiều phụ thuộc | ArchUnit | `core.domain` và `core.application` không import Spring |
| Test | JUnit 5 + Testcontainers (ảnh `postgis/postgis`) | DB thật, locale ICU `vi` |

**Cố ý không dùng:** JPA và Hibernate (database first, mọi truy cập qua routine), Lombok.
Thêm thư viện nào khác cũng phải hỏi chủ dự án trước.

### Mô phỏng GPS (chưa làm, nhóm khác làm riêng)

| Việc | Công nghệ |
|---|---|
| Sinh chuyến đi | Java + Eclipse SUMO |
| Gửi GPS | gRPC stream tới DE |
| Vận chuyển | Kafka |
| Backend đọc trạng thái | Redis (chỉ đọc) |

### Agent

| Việc | Công nghệ | Phiên bản |
|---|---|---|
| Orchestration | LangGraph | 1.3.6 |
| Checkpoint | langgraph-checkpoint-postgres | 3.3.0 |
| Nhận việc | Redis Streams (consumer group) | |

### Web

| Việc | Công nghệ | Phiên bản | Ghi chú |
|---|---|---|---|
| UI | React + TypeScript | 19 / 7.1 | |
| Build | Vite | 8 | `npm run build` gồm `tsc -b` |
| Điều hướng | React Router (data mode) | 8 | Import từ `react-router`, không cài `react-router-dom` |
| Gọi API | axios | 1.23 | Chỉ qua `shared/api/client.ts` |
| Style | Tailwind CSS 4 + SCSS Modules + clsx | 4.3 | Token khai báo duy nhất trong `@theme` của `app/global.css`; **không inline style** |
| Bản đồ | MapLibre GL JS | 6.23 | Nền từ TileServer GL, cần `setWorkerUrl` |
| Lint, test | oxlint, Vitest | 1.98 / 5.1 | |
| Runtime | Node | ≥ 22.22 | |

**Cố ý không dùng:** ORM và migration sinh từ model (database first), Redux / React Query /
tailwind-merge / thư viện UI ngoài (giữ hệ thiết kế riêng), HTTP giữa backend và agent (chỉ Redis Streams).

### Hạ tầng và dữ liệu

| Thành phần | Công nghệ | Cổng | Chạy ở đâu |
|---|---|---|---|
| Database | PostgreSQL + PostGIS, locale ICU `vi` | 5432 | Cài trên máy, **không** trong Docker, `docker compose down -v` không xóa |
| Cache, stream | Redis 8 (AOF bật) | 6379 | Docker `evfleet-redis`, volume `evfleet-redisdata` |
| Nền bản đồ | TileServer GL | 8081 | Docker `hanoi-tileserver`, cần `data/hanoi.mbtiles` |
| Tìm đường | GraphHopper 11 | 8989 | Docker `hanoi-graphhopper`, cần `raw/hanoi.osm.pbf` |
| API | FastAPI | 8000 | Tiến trình trên máy |
| Web dev | Vite | 5173 | Tiến trình trên máy |

Hai file bản đồ nặng nên không nằm trong git. Dữ liệu OSM cắt bằng `osmium`.

## 8. Hiện trạng

**Backend API bản Python — đang chạy, 21 endpoint, 262 hàm test (có `parametrize` nên số ca thực tế nhiều hơn).**

| Phần | Trạng thái |
|---|---|
| Backend dùng chung (lớp cha, cache, dạng lỗi, transaction, `X-Request-ID`) | Xong |
| Module `station` | Đọc và ghi, 6 endpoint: `GET /stations`, `GET /stations/{id}`, `GET /stations/tiles/{z}/{x}/{y}`, `POST /stations`, `PUT /stations/{id}`, `PUT /stations/{id}/status`, `DELETE /stations/{id}` (xóa mềm) |
| Module `category` | Chỉ đọc: `GET /categories` |
| Module `ward` | Chỉ đọc: `GET /wards` |
| Module `scenario` | Đọc và ghi, 11 endpoint: `/scenarios` (6) và `/scenario-events` (5) |
| Module `routing` | `GET /routes`, gọi GraphHopper |
| Các module còn lại (`dispatch`, `hitl`, `demand`, `h3grid`, `planning`, `scorecard`) | **Chỉ có `__init__.py` rỗng.** Không có endpoint khung, không có endpoint trả dữ liệu mẫu |
| Giữ chỗ, cảnh báo, proposal | Chưa có bảng, chưa có endpoint |
| Đăng nhập | Chưa có |

**Backend API bản Java — khung xong, đủ 21/21 endpoint, 575 hàm test.**

| Giai đoạn | Trạng thái |
|---|---|
| 1. Khảo sát 21 endpoint và hành vi phải giữ | Xong |
| 2. Cập nhật tài liệu (file này, `CLAUDE.md`, `architect.md`, `README.md`) | Xong |
| 3. Khung Java (`app/backend-java/`, Maven Wrapper, 5 tầng, ArchUnit, Actuator, Testcontainers) | Xong |
| 4. Chuyển 21 endpoint theo nhóm, đối chiếu từng nhóm với bản Python | Xong — đủ 21/21: `GET /wards`, `GET /categories`, cả bảy endpoint của `/stations`, 11 endpoint của `/scenarios` và `/scenario-events`, `GET /routes`. Đối chiếu trực tiếp 264 request: 0 lệch thật |
| 5. Nối agent qua outbox và Redis Streams | Chưa làm, phải chốt contract message trước |
| 6. Docker Compose và CI cho dịch vụ Java | Xong — `app/backend-java/Dockerfile` hai tầng, service `api-java` nằm trong profile `api` của `app/docker-compose.yml`, CI bốn job ở `.github/workflows/ci.yml` |

**Các phần khác.**

| Phần | Trạng thái |
|---|---|
| Agent | Mới là khung thư mục, `main.py` in thông báo rồi thoát |
| Web | Tổng quan, Bản đồ, ba trang quản lý trạm (`/stations/car`, `/stations/motorbike`, `/stations/swap`), trang Kịch bản lấy dữ liệu thật; xe, đề xuất, nhu cầu là dữ liệu mẫu trong `src/mocks/` |
| Nối GraphHopper | Đã có `GET /routes` và bảng tìm đường trên trang Bản đồ; chưa dùng trong đề xuất, nên đường nối trong đề xuất vẫn là đường thẳng |
| Mô phỏng GPS, DE, Kafka | Chưa có gì trong repo |
| CI | Xong — `.github/workflows/ci.yml`: Java (`./mvnw -B test`), ảnh Docker của API Java, Python + agent (ruff, lint-imports, pytest trên PostGIS tạm), web (lint, build, vitest) |
| Dockerfile | Đã có cho API Java; **chưa có** cho backend Python và agent |
| Typecheck Python, test với Redis thật | Chưa có |

## 9. Rủi ro và nợ kỹ thuật

| Rủi ro | Ảnh hưởng | Hướng xử lý |
|---|---|---|
| Chưa có xác thực | Không triển khai thật được | Chốt cách đăng nhập rồi làm trước mọi endpoint ghi; `deleted_by` hiện lấy từ thanh bên là tạm |
| Số chỗ trống là số mô phỏng | Quyết định điều phối dựa trên số không thật | Thay `station_port_busy`, `station_counts` khi có telemetry; màn hình phải luôn ghi rõ |
| Chưa có Dockerfile cho backend Python và agent | Mỗi máy dựng một kiểu | API Java đã có `Dockerfile`; hai phần Python vẫn chạy thẳng trên máy |
| CI chưa chạy lần nào trên GitHub | File workflow mới viết, chỉ mới kiểm được bằng cách chạy tay từng lệnh trên máy | Lần push đầu lên GitHub phải xem kỹ bốn job, nhất là job Python vì nó tự dựng PostGIS |
| Hợp đồng đi trước phần lớn hiện thực | Kiểu dữ liệu trong `features/*/model/types.ts` là tạm, dễ lệch | Có endpoint thì sửa kiểu theo hợp đồng ngay |
| Quyết định duyệt, từ chối chỉ lưu trong bộ nhớ web | Tải lại trang là mất | Làm module `hitl` và bảng quyết định |
| Routine của module ghi nhầm bảng module khác | Vỡ ranh giới module | Chưa có công cụ kiểm tra, phải xem khi review |
| Chạy song song hai backend trên cùng Redis | Hai bản ghi đè cache của nhau; bản này đọc phải cache bản kia ghi | Chấp nhận: hai bản dùng **chung cache Redis**, cùng namespace và cùng khóa phiên bản. Nên tắt một bản khi đối chiếu, hoặc dùng `CACHE_BACKEND=memory` |
| Bản Java trả 422 còn bản Python trả 400 cho request sai | Khi đối chiếu hai bản sẽ lệch ở mọi ca request sai | Đây là chênh lệch **cố ý**, phải ghi thành ngoại lệ trong script đối chiếu; thân lỗi và `error.code` vẫn giống hệt |
| Tài liệu cũ hơn code | Sửa tài liệu theo tài liệu cũ sẽ nhân đôi cái sai | Luôn tin code; mục 8 của file này đã dựng lại từ code ngày 29/12/2026 |
| `openapi.yaml` lệch code ở 6 chỗ | Sinh code hoặc viết test theo hợp đồng sẽ sai | Nặng nhất: thân request `PUT /stations/{id}` sai thụt lề nên `properties:` rỗng. Hành vi đang chạy là chuẩn; sửa hợp đồng phải hỏi chủ dự án |
