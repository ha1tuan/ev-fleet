# Kiến trúc

Backend điều phối sạc và đổi pin cho đội xe điện. API viết bằng Python (FastAPI) theo Clean Architecture. Agent cũng viết bằng Python (LangGraph), chọn trạm và viết lý do cho đề xuất. Backend và agent là hai tiến trình riêng, chỉ trao đổi qua Redis Streams, không gọi HTTP và không import code của nhau.

## Cây thư mục

```
contracts/openapi.yaml       hợp đồng API, nguồn để sinh model Pydantic
backend/
  pyproject.toml             dependency, cấu hình pytest và ruff
  .importlinter              quy tắc chiều phụ thuộc giữa các tầng
  db/schema.sql              nguồn duy nhất của cấu trúc bảng (DB first), chưa có công cụ migration
  src/evfleet/
    host/                    main.py và nơi duy nhất nối các tầng (DI viết tay)
    api/                     middleware, controller/<module>, event/<module>, response, apigen (sinh tự động)
    core/domain/             entity, lỗi nghiệp vụ; shared/ dùng chung
    core/application/        use case; ports_in.py cho api gọi, ports_out.py cho infrastructure hiện thực
    core/infrastructure/
      persistence/           transaction trong ContextVar
      repositories/<module>/ câu SQL
      gateway/<module>/      chỗ duy nhất được gọi sang module khác
      services/              outbox, stream (Redis)
  tests/test_arch.py         bảng ALLOWED: module nào được gọi module nào
agent/src/                   consumer, infrastructure, orchestration/{graphs,nodes,session,state}
agent/tests/e2e_worker.py    worker cho test luồng sự kiện, không phải test pytest
```

## Chiều phụ thuộc

`host` → `api`, `infrastructure` → `application` → `domain`. `api` và `infrastructure` không import nhau, chỉ gặp nhau qua interface (`typing.Protocol`) của `application`.

## Luồng sự kiện

Backend ghi `alert.raised.v1` vào outbox → stream `agent.requests` → agent gửi `proposal.drafted.v1` vào `agent.results` → backend lưu proposal.
