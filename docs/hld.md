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
        │  Backend API     │───────────────▶│  GraphHopper   │
        │  FastAPI         │   (chưa nối)   │  (8989)        │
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

## 3. Các khối chính

| Khối | Thư mục | Trách nhiệm | Không làm |
|---|---|---|---|
| Web điều hành | `app/front-end/` | Hiển thị trạm, xe, đề xuất; thao tác duyệt/từ chối; quản lý trạm | Không chứa nghiệp vụ tính toán, không gọi database |
| Backend API | `app/backend/` | Hợp đồng API, quy tắc nghiệp vụ, giữ chỗ, sinh cảnh báo, lưu proposal | Không gọi LLM, không chứa logic chọn trạm của agent |
| Agent AI | `app/agent/` | Chọn trạm trong `options` của cảnh báo, viết lý do | Không gọi API backend, không ghi database nghiệp vụ |
| Database | `app/db/` | Bảng, function, procedure; nguồn duy nhất của cấu trúc dữ liệu | Không chứa quy tắc nghiệp vụ (nằm ở `domain`) |
| Bản đồ Hà Nội | `app/hanoi-map/` | Nền bản đồ vector, tìm đường | |
| Hợp đồng | `app/contracts/openapi.yaml` | Nguồn chung của backend và web | |

### 3.1 Backend — Clean Architecture

Bốn tầng, phụ thuộc chỉ đi vào trong: `host` → `api`, `infrastructure` → `application` → `domain`.
`api` và `infrastructure` không biết nhau, chỉ gặp qua interface (`abc.ABC`) khai báo ở `application`
(`ports_in.py` cho chiều vào, `ports_out.py` cho chiều ra). `host/` là nơi duy nhất nối dây (DI viết tay).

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

### 4.3 Giữ chỗ

Hạn 15 phút. Mỗi `unit_id` chỉ có một giữ chỗ `active`. Chọn chỗ bằng `FOR UPDATE SKIP LOCKED`,
hết chỗ trả 409 `SLOT_UNAVAILABLE`. `POST /reservations` cần header `Idempotency-Key`.
Không cache giữ chỗ và số chỗ trống.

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
| Hạ tầng kỹ thuật | `schema_migrations`, outbox, `processed_event` |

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
| Lỗi | `{"error":{"code","message","request_id"}}`. Sai định dạng → 400 `INVALID_REQUEST`; lỗi không khai báo → 500 `INTERNAL`, chi tiết chỉ vào log. Client rẽ nhánh theo `code`, không theo `message` |
| Cache | Tắt mặc định; bật bằng `cache_namespace` + `cache_ttl_s` ở service, áp cho danh sách và chi tiết. `CACHE_BACKEND=memory` khi chạy một tiến trình, `redis` khi nhiều tiến trình. Redis lỗi thì đọc thẳng database |
| Log, truy vết | `logging` chuẩn, luôn kèm `request_id` từ `RequestIdMiddleware` |
| Giám sát | `prometheus-client` đã có trong requirements, chưa gắn endpoint |
| Cấu hình | `app/.env`, đọc một lần qua `load_settings()` trong `host/settings.py`; không gọi `os.environ` ở nơi khác |
| Xác thực | **Chưa có.** API chỉ nghe ở `127.0.0.1`, dev dùng `DEV_API_TOKEN` trong danh sách `API_TOKENS`. Cách đăng nhập thật chưa chốt |
| Truy cập chéo | Backend không bật CORS; web dev đi qua proxy của Vite |

## 7. Công nghệ

### Backend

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

| Phần | Trạng thái |
|---|---|
| Backend dùng chung (lớp cha, cache, dạng lỗi, transaction) | Xong |
| Module `station` | Đọc và ghi: `GET /stations`, `/stations/{id}`, `/stations/tiles/{z}/{x}/{y}`, `POST /stations`, `PUT /stations/{id}`, `PUT /stations/{id}/status`, `DELETE /stations/{id}` (xóa mềm) |
| Module `category` | Chỉ đọc: `GET /categories` |
| Các module nghiệp vụ còn lại | Chưa làm |
| Agent | Mới là khung thư mục, `main.py` in thông báo rồi thoát |
| Web | Tổng quan, Bản đồ, ba trang quản lý trạm (`/stations/car`, `/stations/motorbike`, `/stations/swap`) lấy dữ liệu thật; xe, đề xuất, nhu cầu là dữ liệu mẫu trong `src/mocks/` |
| Đăng nhập | Chưa có |
| Nối GraphHopper | Đã có `GET /routes` và bảng tìm đường trên trang Bản đồ; chưa dùng trong đề xuất, nên đường nối trong đề xuất vẫn là đường thẳng |
| CI, Dockerfile cho backend và agent, typecheck Python, test với Redis thật | Chưa có |

## 9. Rủi ro và nợ kỹ thuật

| Rủi ro | Ảnh hưởng | Hướng xử lý |
|---|---|---|
| Chưa có xác thực | Không triển khai thật được | Chốt cách đăng nhập rồi làm trước mọi endpoint ghi; `deleted_by` hiện lấy từ thanh bên là tạm |
| Số chỗ trống là số mô phỏng | Quyết định điều phối dựa trên số không thật | Thay `station_port_busy`, `station_counts` khi có telemetry; màn hình phải luôn ghi rõ |
| Chưa có CI | Quy tắc kiến trúc và test chỉ được kiểm tra khi nhớ chạy tay | Dựng CI chạy đúng bộ lệnh ở CLAUDE.md |
| Chưa có Dockerfile cho backend và agent | Mỗi máy dựng một kiểu | |
| Hợp đồng đi trước phần lớn hiện thực | Kiểu dữ liệu trong `features/*/model/types.ts` là tạm, dễ lệch | Có endpoint thì sửa kiểu theo hợp đồng ngay |
| Quyết định duyệt, từ chối chỉ lưu trong bộ nhớ web | Tải lại trang là mất | Làm module `hitl` và bảng quyết định |
| Routine của module ghi nhầm bảng module khác | Vỡ ranh giới module | Chưa có công cụ kiểm tra, phải xem khi review |
