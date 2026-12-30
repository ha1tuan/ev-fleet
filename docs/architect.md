# Kiến trúc

> Mức cao hơn (phạm vi, các khối, công nghệ, hiện trạng): [hld.md](hld.md).

Backend điều phối sạc và đổi pin cho đội xe điện. API **đang chạy** bằng Python (FastAPI) theo Clean Architecture, **đang chuyển sang Java 21 + Spring Boot** ở `app/back-end/` (khung xong, đủ 21/21 endpoint, xem mục 8 của [hld.md](hld.md)). Agent viết bằng Python (LangGraph), chọn trạm và viết lý do cho đề xuất; agent **giữ nguyên Python**. Backend và agent là hai tiến trình riêng, chỉ trao đổi qua Redis Streams, không gọi HTTP và không import code của nhau.

## Cây thư mục

```
app/contracts/openapi.yaml       hợp đồng API
app/db/                          schema.sql và sql/, nguồn duy nhất của cấu trúc database (DB first)
app/back-end/                    API và nghiệp vụ (Java 21, Spring Boot), cây thư mục trong app/back-end/CLAUDE.md
app/agent/src/                   consumer, infrastructure, orchestration/{graphs,nodes,session,state}
app/agent/tests/e2e_worker.py    worker cho test luồng sự kiện, không phải test pytest
```

## Chiều phụ thuộc

`host` → `api`, `infrastructure` → `application` → `domain`. `api` và `infrastructure` không import nhau, chỉ gặp nhau qua interface của `application`.

| | Backend (`app/back-end/`) | Agent (`app/agent/`) |
|---|---|---|
| Tên gói | `host`, `api`, `core.domain`, `core.application`, `core.infrastructure` | `consumer`, `infrastructure`, `orchestration` |
| Interface | `interface` trong `ports_in`, `ports_out` | `abc.ABC` |
| Công cụ kiểm | ArchUnit | `import-linter` (`.importlinter`) |
| Ràng buộc thêm | `core.domain` và `core.application` **không import Spring** | `orchestration` không import `consumer`, `infrastructure`, không dùng `redis` trực tiếp |

Nới quy tắc kiến trúc phải hỏi chủ dự án trước.

## Đọc và ghi database

`api` → service → repository → function hoặc procedure trong PostgreSQL. Service mở transaction và dùng cache Redis cho phần đọc; repository chỉ gọi routine. Lớp cha nằm trong `core/application/shared` và `core/infrastructure/persistence`. Quy ước: [app/db/CLAUDE.md](../app/db/CLAUDE.md) (database, routine) và [app/back-end/CLAUDE.md](../app/back-end/CLAUDE.md) (API).

## Đọc trạng thái xe

Backend **chỉ đọc** trạng thái xe và trạm từ Redis. Backend không mở cổng gRPC, không nhận và không lưu GPS thô: GPS đi từ bộ mô phỏng qua gRPC tới DE, rồi qua Kafka vào Redis. Ba khối đó chưa tồn tại trong repo.

## Luồng sự kiện

Backend ghi `alert.raised.v1` vào outbox **trong cùng transaction với dữ liệu nghiệp vụ** → stream `agent.requests` → agent gửi `proposal.drafted.v1` vào `agent.results` → backend kiểm tra rồi mới lưu proposal. Agent không được ghi thẳng vào bảng nghiệp vụ.

Mỗi message mang `message_id`, `schema_version`, `correlation_id`; hai bên đều phải chịu được message trùng.

Chưa có code: bảng `outbox` và `processed_event` chưa tồn tại, contract message chưa chốt.
