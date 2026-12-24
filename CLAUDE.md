# CLAUDE.md

> Repo đang là **khung thư mục**: chưa có endpoint, bảng, use case hay luồng sự kiện nào chạy được. Các mục dưới là quy ước phải theo khi viết code.

## 1. Overview

Backend điều phối sạc và đổi pin cho đội xe điện. API (FastAPI) và agent (LangGraph) đều viết bằng Python, chạy thành hai tiến trình riêng. Cây thư mục, vai trò từng tầng và luồng sự kiện: [docs/architect.md](docs/architect.md). Đọc file này trước khi thêm file hoặc module.

## 2. Tech Stack & Key Conventions

- Python 3.13 trở lên. PostgreSQL, Redis.
- Backend: fastapi, uvicorn, psycopg 3 (async), redis. Phiên bản khai báo trong `backend/pyproject.toml`.
- Agent: langgraph 1.3.5, redis 8.2.1 (chưa có file khai báo dependency).
- **Module:** `h3grid hitl routing demand station dispatch scorecard planning scenario`. Dùng cùng tên thư mục ở mọi tầng. Chỉ tạo thư mục ở `api` và `infrastructure` khi module cần tới.
- **Import:** `domain` và `application` chỉ dùng thư viện chuẩn, `domain` cùng module và `domain/shared`. `api` và `infrastructure` không import nhau.
- **Interface:** khai báo bằng `typing.Protocol` trong `ports_in.py`, `ports_out.py`. Entity dùng `dataclass`, không dùng Pydantic ngoài tầng `api`.
- **Validation:** khai báo trong `openapi.yaml`, model Pydantic sinh ra tự kiểm tra. Quy tắc nghiệp vụ đặt trong `domain`.
- **Lỗi:** khai báo `XxxError` trong `domain`, nối với HTTP trong `controller/<module>/errors.py`. Request sai định dạng trả 400 `INVALID_REQUEST`. Lỗi không khai báo trả 500 `INTERNAL`, chi tiết chỉ ghi log. Dạng lỗi: `{"error":{"code","message","request_id"}}`.
- **Log:** `logging` kèm `request_id`.
- **Database (DB first):** `backend/db/schema.sql` là nguồn duy nhất của cấu trúc bảng. Đổi bảng, cột, ràng buộc, index ở đó trước, rồi mới sửa repository và entity theo. Tên và kiểu trong câu SQL phải khớp với schema.
- **Transaction:** mở bằng `Transactor.in_tx()` ở use case; repository lấy kết nối đang mở từ `persistence`, không tự mở.
- **JSON:** snake_case, thời gian RFC 3339 UTC, mét, giây, SoC 0–100. Tên trong code dùng tiếng Anh, comment dùng tiếng Việt.

## 3. Commands & Verification

Chạy từ thư mục gốc của repo, trong Bash. Trên Windows dùng Git Bash và thay `.venv/bin` bằng `.venv/Scripts`.

```bash
# install (pip 25.1 trở lên mới có --group)
python3 -m venv .venv && source .venv/bin/activate
python -m pip install -U pip
pip install -e backend --group backend/pyproject.toml:dev
pip install langgraph==1.3.5 redis==8.2.1

# dev: cả hai mới chỉ in thông báo rồi thoát
python -m evfleet.host.main
(cd agent && PYTHONPATH=src python src/main.py)

# sinh lại model sau khi sửa contracts/openapi.yaml (lỗi nếu file chưa có schema nào)
datamodel-codegen --input contracts/openapi.yaml --input-file-type openapi --output-model-type pydantic_v2.BaseModel --target-python-version 3.13 --disable-timestamp --output backend/src/evfleet/api/apigen/models.py
```

**Tối thiểu trước khi hoàn thành task** (không cần database):

```bash
(cd backend && ruff check . && ruff format --check . && PYTHONPATH=src lint-imports && pytest)
(cd agent && PYTHONPATH=src lint-imports)
```

Chưa có: test với PostgreSQL và Redis thật, CI, Dockerfile, docker-compose, typecheck.

## 4. Boundaries (Do / Ask / Never)

**Always**
- Thêm endpoint: sửa `openapi.yaml` → sinh lại model → controller → use case → repository → nối trong `host/`.
- Thay đổi dữ liệu lưu trữ: sửa `schema.sql` → áp vào database → repository → entity và use case.
- Gọi module khác qua `infrastructure/gateway/<module>`, và module đó phải có trong bảng `ALLOWED` của `backend/tests/test_arch.py`.
- Ghi sự kiện bằng outbox trong cùng transaction với dữ liệu nghiệp vụ.
- Thêm test cho nhánh lỗi, không chỉ nhánh thành công.

**Ask first**
- Sửa `backend/db/schema.sql`, `contracts/openapi.yaml`, tên hoặc cấu trúc sự kiện `*.v1`.
- Sửa phần xác thực.
- Sửa bảng `ALLOWED`, `backend/.importlinter` hoặc `agent/.importlinter`.
- Thêm hoặc nâng dependency.

**Never**
- Sửa tay `api/apigen/models.py`.
- Tạo hoặc sửa bảng từ code Python: không dùng ORM `create_all`, không tự sinh migration từ model, không chạy DDL trong ứng dụng.
- Commit secret, chuỗi kết nối thật hoặc `.venv/`.
- Chạy test vào database có dữ liệu cần giữ.
- Nới quy tắc kiến trúc, bỏ qua hoặc xóa test để qua kiểm tra.
- Chạy `git push --force`, `git reset --hard`, `git clean -fd` khi chưa được yêu cầu.

## 5. Gotchas & Domain Rules

**Dễ lỗi**
- psycopg async không chạy với `ProactorEventLoop`, event loop mặc định trên Windows. Khi chạy trên Windows phải dùng `SelectorEventLoop`.
- FastAPI mặc định trả 422 khi request sai. Phải đăng ký handler đổi sang 400 `INVALID_REQUEST`.
- Outbox có thể gửi trùng. Mọi nơi nhận phải chịu được trùng (`processed_event`, `alert_id` duy nhất).

**Nghiệp vụ**
- Giữ chỗ có hạn 15 phút.
- Mỗi `unit_id` chỉ có một giữ chỗ `active`. Chọn chỗ bằng `FOR UPDATE SKIP LOCKED`; hết chỗ trả 409 `SLOT_UNAVAILABLE`.
- Agent chỉ được chọn trạm có trong `options` của cảnh báo, nếu không backend từ chối.
- Mỗi cảnh báo có tối đa một proposal. `alert_id` cũng là `thread_id` của LangGraph.
- Sự kiện xử lý lỗi 3 lần thì chuyển sang stream `.dead`.

## 6. References

- Trong repo: `docs/architect.md`, `contracts/openapi.yaml`, `backend/tests/test_arch.py`, `backend/.importlinter`, `agent/.importlinter`. Chưa có README.
- Ngoài repo (bản nháp, cần quyền xem): [Thiết kế mã nguồn](https://claude.ai/artifact/RFpjdzQANgEocu6ZwZGH8D), [Schema API](https://claude.ai/artifact/USX527JRQAb9qqXDed6bU2), [Kiến trúc từng FR](https://claude.ai/artifact/5cuXu8zRwQPf71aR9q9exz). Bản thiết kế mã nguồn viết cho Go: lấy phần kiến trúc và nghiệp vụ, bỏ phần công cụ Go. Khi tài liệu khác code, tin code.
