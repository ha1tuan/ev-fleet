# Kiến trúc

> Mức cao hơn (phạm vi, các khối, công nghệ, hiện trạng): [hld.md](hld.md).

Backend điều phối sạc và đổi pin cho đội xe điện. API viết bằng Python (FastAPI) theo Clean Architecture. Agent cũng viết bằng Python (LangGraph), chọn trạm và viết lý do cho đề xuất. Backend và agent là hai tiến trình riêng, chỉ trao đổi qua Redis Streams, không gọi HTTP và không import code của nhau.

## Cây thư mục

```
app/contracts/openapi.yaml       hợp đồng API, nguồn để sinh model Pydantic
app/db/                          schema.sql và sql/, nguồn duy nhất của cấu trúc database (DB first)
app/backend/                     API và nghiệp vụ, cây thư mục nằm trong app/backend/CLAUDE.md
app/agent/src/                   consumer, infrastructure, orchestration/{graphs,nodes,session,state}
app/agent/tests/e2e_worker.py    worker cho test luồng sự kiện, không phải test pytest
```

## Chiều phụ thuộc

`host` → `api`, `infrastructure` → `application` → `domain`. `api` và `infrastructure` không import nhau, chỉ gặp nhau qua interface (`abc.ABC`) của `application`.

## Đọc và ghi database

`api` → service → repository → function hoặc procedure trong PostgreSQL. Service mở transaction và dùng cache Redis cho phần đọc; repository chỉ gọi routine. Lớp cha nằm trong `core/application/shared` và `core/infrastructure/persistence`. Quy ước: [app/backend/CLAUDE.md](../app/backend/CLAUDE.md).

## Luồng sự kiện

Backend ghi `alert.raised.v1` vào outbox → stream `agent.requests` → agent gửi `proposal.drafted.v1` vào `agent.results` → backend lưu proposal.
