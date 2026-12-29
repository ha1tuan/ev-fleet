# Kiến trúc

> Mức cao hơn (phạm vi, các khối, công nghệ, hiện trạng): [hld.md](hld.md).

Backend điều phối sạc và đổi pin cho đội xe điện. API **đang chạy** bằng Python (FastAPI) theo Clean Architecture, **đang chuyển sang Java 21 + Spring Boot** ở `app/backend-java/` (khung xong, 2/21 endpoint, xem mục 8 của [hld.md](hld.md)). Agent viết bằng Python (LangGraph), chọn trạm và viết lý do cho đề xuất; agent **giữ nguyên Python**. Backend và agent là hai tiến trình riêng, chỉ trao đổi qua Redis Streams, không gọi HTTP và không import code của nhau.

## Cây thư mục

```
app/contracts/openapi.yaml       hợp đồng API, nguồn để sinh model Pydantic
app/db/                          schema.sql và sql/, nguồn duy nhất của cấu trúc database (DB first)
app/backend/                     API và nghiệp vụ bản Python, cây thư mục nằm trong app/backend/CLAUDE.md
app/backend-java/                API và nghiệp vụ bản Java (khung + GET /wards, GET /categories)
app/agent/src/                   consumer, infrastructure, orchestration/{graphs,nodes,session,state}
app/agent/tests/e2e_worker.py    worker cho test luồng sự kiện, không phải test pytest
```

## Chiều phụ thuộc

`host` → `api`, `infrastructure` → `application` → `domain`. `api` và `infrastructure` không import nhau, chỉ gặp nhau qua interface của `application`.

| | Bản Python (`app/backend/`) | Bản Java (`app/backend-java/`) |
|---|---|---|
| Tên gói | `host`, `api`, `core/{domain,application,infrastructure}` | `host`, `api`, `core.domain`, `core.application`, `core.infrastructure` |
| Interface | `abc.ABC` trong `ports_in.py`, `ports_out.py`. Không dùng `typing.Protocol` | `interface` trong `ports_in`, `ports_out` |
| Công cụ kiểm | `import-linter` (`.importlinter`) và bảng `ALLOWED` trong `tests/test_arch.py` | ArchUnit |
| Ràng buộc thêm | | `core.domain` và `core.application` **không import Spring** |

Nới quy tắc kiến trúc phải hỏi chủ dự án trước.

## Đọc và ghi database

`api` → service → repository → function hoặc procedure trong PostgreSQL. Service mở transaction và dùng cache Redis cho phần đọc; repository chỉ gọi routine. Lớp cha nằm trong `core/application/shared` và `core/infrastructure/persistence`. Quy ước: [app/backend/CLAUDE.md](../app/backend/CLAUDE.md).

## Đọc trạng thái xe

Backend **chỉ đọc** trạng thái xe và trạm từ Redis. Backend không mở cổng gRPC, không nhận và không lưu GPS thô: GPS đi từ bộ mô phỏng qua gRPC tới DE, rồi qua Kafka vào Redis. Ba khối đó chưa tồn tại trong repo.

## Luồng sự kiện

Backend ghi `alert.raised.v1` vào outbox **trong cùng transaction với dữ liệu nghiệp vụ** → stream `agent.requests` → agent gửi `proposal.drafted.v1` vào `agent.results` → backend kiểm tra rồi mới lưu proposal. Agent không được ghi thẳng vào bảng nghiệp vụ.

Mỗi message mang `message_id`, `schema_version`, `correlation_id`; hai bên đều phải chịu được message trùng.

Chưa có code: bảng `outbox` và `processed_event` chưa tồn tại, contract message chưa chốt.
