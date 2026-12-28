# CLAUDE.md

> Nguyên tắc viết code backend. Phần chung của cả repo nằm ở [CLAUDE.md gốc](../../CLAUDE.md). Đã có **phần dùng chung** (lớp cha, cache, dạng lỗi), module `station` đọc và ghi (`GET /stations`, `/stations/{id}`, `/stations/tiles/{z}/{x}/{y}`, `POST /stations`, `PUT /stations/{id}`, `PUT /stations/{id}/status`, `DELETE /stations/{id}` xóa mềm), module `scenario` đọc và ghi (11 endpoint của `/scenarios` và `/scenario-events`, kể cả `PUT /scenarios/{id}/active`), module `category` chỉ đọc (`GET /categories`) và module `ward` chỉ đọc (`GET /wards`, 126 phường của Hà Nội). Chưa có đăng nhập, nên API chỉ nghe ở `127.0.0.1`.

## 1. Tổng quan

API điều phối sạc và đổi pin cho đội xe điện, viết bằng Python (FastAPI) theo Clean Architecture. Kiến trúc đầy đủ: [docs/architect.md](../../docs/architect.md).

## 2. Cấu trúc

```
src/
  host/                              main.py, app.py, settings.py; nơi duy nhất nối các tầng (DI viết tay)
  api/
    controller/<module>/             router.py, request.py, mapper.py, errors.py; shared/ có request cha
    event/<module>/                  nơi nhận sự kiện
    middleware/  response/           request_id, dạng lỗi chung
    apigen/models.py                 sinh từ openapi.yaml, không sửa tay
  core/domain/<module>/              entity, lỗi nghiệp vụ; shared/ dùng chung
  core/application/<module>/         use case, dto.py, ports_in.py, ports_out.py; shared/ có lớp cha
  core/infrastructure/
    persistence/                     transaction trong ContextVar, gọi routine, repository cha
    repositories/<module>/           khai báo routine và lỗi của module, không có câu SQL
    gateway/<module>/                chỗ duy nhất được gọi sang module khác
    services/<dịch vụ>/              cache, outbox, stream, dịch vụ ngoài
tests/
```

Import bắt đầu từ `api`, `core` hoặc `host`, ví dụ `from core.application.shared.dto import PageDto`.

Database nằm trong `app/`, ngang hàng với `backend/`:

```
db/
  schema.sql                         bảng, function, procedure mới nhất, dùng để tạo database mới
  sql/NNNN_<mô_tả>.sql               từng thay đổi, dùng để nâng cấp database đang có
```

**Module:** `category ward h3grid hitl routing demand station dispatch scorecard planning scenario`.
`category` là danh mục dùng chung (bảng `core.category_group`, `core.category`): mã hợp lệ và nhãn tiếng Việt cho các tham số dạng danh sách, ví dụ `categories` của trạm. Dùng cùng tên thư mục ở mọi tầng. Chỉ tạo thư mục ở `api` và `infrastructure` khi module cần tới.

**Chiều phụ thuộc:** `host` → `api`, `infrastructure` → `application` → `domain`.
- `api` và `infrastructure` không import nhau, chỉ gặp nhau qua interface của `application`.
- `domain` và `application` chỉ dùng thư viện chuẩn, Pydantic, phần cùng module và phần `shared` của hai tầng này.
- Gọi module khác qua `infrastructure/gateway/<module>`, và module đó phải có trong bảng `ALLOWED` của `tests/test_arch.py`.

**Công nghệ:** Python 3.13 trở lên, fastapi, uvicorn, psycopg 3 (async), redis. Phiên bản khai báo trong `pyproject.toml`.

## 3. Quy tắc viết code

### Interface

- Khai báo bằng `abc.ABC` và `@abstractmethod`: `ports_in.py` cho `api` gọi, `ports_out.py` cho `infrastructure` hiện thực. Không dùng `typing.Protocol`.
- Lớp hiện thực phải kế thừa interface.

```python
class RouteEngine(ABC):
    @abstractmethod
    async def find(self, start: LatLng, end: LatLng, vehicle: VehicleType) -> Route:
        """Tìm đường, báo lỗi bằng các lỗi trong domain/routing."""


class GraphHopperEngine(RouteEngine): ...
```

### Pydantic

- Entity, DTO và request đều là `BaseModel`, không dùng `dataclass`.
- Entity và DTO của use case đặt `frozen=True`.
- Lỗi nghiệp vụ là `Exception` thường.

### DTO

Dữ liệu qua mỗi ranh giới phải có class riêng, không truyền `dict` thô.

| Ranh giới | Class | Đặt ở |
|---|---|---|
| Client gửi vào | `GetRouteRequest` | `api/controller/<module>/request.py`, viết tay |
| Trả cho client | `RouteResponseDto` | `api/apigen/models.py`, sinh từ `openapi.yaml` |
| `api` ↔ use case | `FindRouteInputDto`, `FindRouteOutputDto` | `core/application/<module>/dto.py` |
| Dịch vụ ngoài trả về | `GraphHopperRouteDto` | `core/infrastructure/services/<dịch vụ>/dto.py` |

- Không đưa entity ra tầng `api`. Đổi giữa request, DTO của use case và response trong `mapper.py`.
- Dịch vụ ngoài trả dữ liệu sai dạng thì báo lỗi nghiệp vụ, không để thành 500 `INTERNAL`.

### Request

- Mỗi endpoint có một class request riêng, nhất là POST và PUT. Không dùng lại class trong `apigen/models.py`, entity hay DTO khác.
- POST và PUT của cùng tài nguyên dùng hai class. Chỉ khai báo trường client được phép gửi.
- Đặt `extra="forbid"` để từ chối trường thừa.
- Trong `openapi.yaml`, khai báo request ngay tại endpoint, không đặt trong `components/schemas`, để không sinh ra class trùng.
- Giới hạn dữ liệu nằm ở hai nơi, nên phải có test so class request với `openapi.yaml`.

```python
class CreateStationRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    name: str = Field(min_length=1, max_length=100)
    kind: Literal["charge", "swap"]


class UpdateStationRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")

    name: str = Field(min_length=1, max_length=100)
    status: Literal["online", "degraded", "offline"]
```

### Lỗi và log

- Class request chỉ kiểm tra định dạng. Quy tắc nghiệp vụ đặt trong `domain`.
- Khai báo `XxxError` trong `domain`, nối với mã HTTP trong `controller/<module>/errors.py`.
- Request sai định dạng trả 400 `INVALID_REQUEST`. Lỗi không khai báo trả 500 `INTERNAL`, chi tiết chỉ ghi log.
- Dạng lỗi: `{"error":{"code","message","request_id"}}`.
- Ghi log bằng `logging`, luôn kèm `request_id`.

### Database

- **DB first:** đổi database trước, sửa code sau. `db/schema.sql` là nguồn duy nhất của cấu trúc bảng. Tên và kiểu trong câu SQL phải khớp với schema.
- **Mọi thay đổi database phải có file trong `db/sql/`:** bảng, cột, ràng buộc, index, function, procedure và cả sửa dữ liệu có sẵn. Thay đổi cấu trúc thì cập nhật `db/schema.sql` trong cùng commit.
  - Tên file: `NNNN_<mô_tả>.sql`, số tăng dần, ví dụ `0002_add_station_status.sql`. Mỗi file một thay đổi.
  - File đã áp vào database dùng chung thì không sửa, không xóa. Sai thì viết file mới.
  - Mỗi file chạy trong một transaction và ghi số của mình vào bảng `schema_migrations`, nên chạy lại lần hai sẽ báo lỗi và không đổi gì.
  - `schema.sql` tạo bảng `schema_migrations` và ghi sẵn các số đã gộp, để database mới không chạy lại file cũ.
  - Ngoại lệ: `schema.sql` mới gộp tới `0001`. Chưa gộp `0002_core_tables.sql`, `0003_station_read.sql` (cần PostGIS), `0004_category_tables.sql`, `0005_station_category_filter.sql`, `0006_category_read.sql`, `0007_station_write.sql`, `0008_station_status.sql`, `0009_station_create_children.sql`, `0010_station_list_address.sql`, `0011_station_get_fields.sql`, `0012_scenario_tables.sql`, `0013_ward_read.sql`, `0014_scenario_routines.sql`, `0015_scenario_get_vehicle_counts.sql` và `0016_scenario_set_active.sql`. Database mới tạo bằng `db/init-local.sh`, script này áp lần lượt mọi file trong `db/sql/` nên không dùng tới `schema.sql`; gộp thêm file vào `schema.sql` sẽ làm database mới áp hai lần.
  - Thêm cột `NOT NULL` vào bảng đã có dữ liệu: phải có `DEFAULT`, hoặc điền dữ liệu trước rồi mới đặt `NOT NULL`.
  - Lệnh làm mất dữ liệu (`DROP`, `DELETE`, thu hẹp kiểu) phải hỏi trước.

```sql
-- db/sql/0002_add_station_status.sql
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0002');

ALTER TABLE station ADD COLUMN status text NOT NULL DEFAULT 'online'
    CHECK (status IN ('online', 'degraded', 'offline'));
COMMIT;
```

- **Transaction:** mở bằng `Transactor.in_tx()` ở use case; repository lấy kết nối đang mở từ `persistence`, không tự mở.
- Ghi sự kiện bằng outbox trong cùng transaction với dữ liệu nghiệp vụ.

### Function và procedure

**Mọi API đọc và ghi database qua routine**, kể cả danh sách và chi tiết. Repository không viết `SELECT`, `INSERT`, `UPDATE`, `DELETE`.

| API | Routine | Trả về |
|---|---|---|
| Danh sách | `FUNCTION station_list` | một dòng: `total bigint`, `items jsonb[]` |
| Chi tiết | `FUNCTION station_get(p_id)` | `TABLE (...)`, không có dòng là không tìm thấy |
| Thêm, sửa, xóa | `PROCEDURE station_create`, `station_update`, `station_delete` | `INOUT p_id uuid`, `NULL` là không tìm thấy |

- Tham số tên `p_<trường>`, khớp từng trường của DTO. Khi thêm, `p_id` truyền vào là `NULL`, database sinh uuid.
- Routine không `COMMIT` hay `ROLLBACK`. Use case mở transaction.
- Routine chỉ đọc và ghi dữ liệu. Quy tắc nghiệp vụ nằm trong `domain`, gọi từ `validate_*`.
- Routine của module nào chỉ ghi bảng của module đó. Đọc thì được `JOIN` bảng module khác. Không có công cụ kiểm tra điều này, phải xem khi review.
- Đổi danh sách tham số thì `DROP` rồi tạo lại trong cùng một file, vì `CREATE OR REPLACE` sẽ tạo thêm routine trùng tên.
- Mẫu đầy đủ năm routine: [tests/support/widget.sql](tests/support/widget.sql).
- Mỗi module phải có test gọi `assert_routines_match` trong [tests/support/routines.py](tests/support/routines.py) để so routine với DTO.

### Lớp cha

| Module | Service | Repository |
|---|---|---|
| Thêm, sửa, xóa thông thường | `BaseCrudService` | `BaseCrudRepository` |
| Có luật riêng: giữ chỗ, duyệt đề xuất, điều phối | `BaseReadService`, tự viết phần ghi | `BaseReadRepository`, phần ghi gọi `call_procedure` |

```python
class StationRepositoryImpl(BaseCrudRepository[...], StationRepository):
    routine_prefix = "station"
    item_model = StationListItemDto
    detail_model = StationDetailDto
    not_found = StationNotFoundError
    constraint_errors: ClassVar = {"station_name_key": StationNameTakenError}


class StationServiceImpl(BaseCrudService[...], StationService):
    cache_namespace = "station"
    cache_ttl_s = 60  # không khai báo thì không cache

    async def validate_create(self, dto: CreateStationInputDto) -> None:
        """Gọi quy tắc trong domain."""
```

Module mẫu đi đủ các tầng nằm trong [tests/support/](tests/support/), các file `widget*`.

### Dạng trả về

Không bọc thêm `success` hay `data`, client phân biệt bằng mã HTTP.

| API | Mã | Nội dung |
|---|---|---|
| Danh sách | 200 | `{"items", "page", "page_size", "total"}`, `items` là `<Tên>ListItem` |
| Chi tiết | 200 | `<Tên>Detail`, đầy đủ trường |
| Thêm | 201 | `{"id"}` |
| Sửa, xóa | 200 | `{"id"}` |

Class của một dòng trong danh sách và class chi tiết là hai class riêng. Lỗi kế thừa `NotFoundError` tự thành 404, `ConflictError` tự thành 409.

### Cache

- Tắt theo mặc định. Bật bằng `cache_namespace` và `cache_ttl_s` ở service, áp dụng cho danh sách và chi tiết.
- Ghi qua lớp cha thì cache tự làm mới sau commit. Tự viết phần ghi thì phải gọi `_refresh_cache_on_commit()` trong transaction.
- Dữ liệu hiện trong danh sách của module khác thì khai báo `cache_also_invalidates`.
- `CACHE_BACKEND` trong `.env` chọn nơi lưu: `memory` (mặc định, dùng khi phát triển) hoặc `redis`. Chạy nhiều tiến trình thì phải dùng `redis`, vì cache `memory` của tiến trình này không biết tiến trình kia vừa ghi.
- `host` gọi `create_cache()` một lần lúc khởi động và dùng chung cho mọi service.
- Redis lỗi thì đọc thẳng database.
- Sửa database bằng `psql` không làm mới cache, dữ liệu cũ còn tối đa `cache_ttl_s`.
- Không cache giữ chỗ, số chỗ trống và dữ liệu phụ thuộc người đang đăng nhập.

### Lấy danh sách

Áp dụng cho mọi endpoint `GET` trả về nhiều dòng để hiện lên bảng.

- **Luôn phân trang:** `page` từ 1, `page_size` mặc định 20, tối đa 100. Không có endpoint trả hết dữ liệu.
- **Request:** class `List<Tên>Request` kế thừa `PageRequest`, chỉ khai báo bộ lọc và cột sắp xếp được phép dùng. `search` để trống nghĩa là không tìm.
- **Response:** không có dữ liệu thì trả 200 với `items: []`, không trả 404.
- **Function `<module>_list`:**
  - Khóa trong `jsonb_build_object` trùng tên trường của `<Tên>ListItemDto`. Lấy dữ liệu liên quan bằng `JOIN`.
  - **Giá trị luôn truyền bằng `USING`.** Tên cột và chiều sắp xếp lấy từ `CASE`, không ghép tham số vào chuỗi SQL.
  - Chỉ thêm điều kiện khi tham số khác `NULL`. Bộ lọc có `DEFAULT NULL`.
  - `ORDER BY` luôn kết thúc bằng `id`, để dòng không bị lặp hoặc sót giữa các trang.
  - Câu đếm `total` dùng chung `v_where` với câu lấy dữ liệu.
  - Tìm bằng `ILIKE` phải dùng `escape_like(p_search)`.
- **Index:** cột hay lọc hoặc sắp xếp trên bảng lớn phải có index, thêm qua `db/sql/`.
- **Bảng tăng liên tục** (sự kiện, log, lịch sử): phân trang bằng con trỏ `(created_at, id)`, không dùng `OFFSET`, không trả `total`. Response là `{"items", "next_cursor"}`. Phần dùng chung chưa có loại này.
- **Test:** trang đầu, trang vượt quá dữ liệu, từng bộ lọc, sắp xếp khi trùng giá trị, `page_size` quá 100 trả 400.

```python
# api/controller/station/request.py
class ListStationsRequest(PageRequest):
    status: Literal["online", "degraded", "offline"] | None = None
    sort_by: Literal["name", "created_at"] = "created_at"


# api/controller/station/router.py: nhận bằng Annotated[ListStationsRequest, Query()]
```

## 4. Quy trình

**Thêm endpoint**

Mỗi API đọc hoặc ghi cần một routine, nên thường phải làm quy trình "Thay đổi database" trước.

1. Sửa `contracts/openapi.yaml`, sinh lại model.
2. Viết entity và lỗi trong `domain`.
3. Viết DTO, interface và use case trong `application`.
4. Viết repository (khai báo tên routine, lỗi theo ràng buộc) hoặc service trong `infrastructure`.
5. Viết request, mapper, router và bảng lỗi trong `api/controller/<module>`.
6. Nối trong `host/`, rồi thêm test cho nhánh thành công và nhánh lỗi.

**Thay đổi database**
1. Viết file mới trong `db/sql/`.
2. Cập nhật `db/schema.sql` cho khớp, kèm số của file mới.
3. Áp file vào database dev.
4. Sửa repository, rồi entity và use case nếu bị ảnh hưởng.
5. Kiểm tra: database tạo từ `schema.sql` và database cũ sau khi chạy các file mới phải có cùng cấu trúc.

## 5. Lệnh

Cài môi trường: xem [CLAUDE.md gốc](../../CLAUDE.md). Các lệnh dưới chạy từ thư mục gốc của repo.

Kết nối PostgreSQL và Redis khai báo trong `app/.env`, mẫu và tên biến nằm trong [.env.example](../.env.example). Code đọc qua `load_settings()` trong `host/settings.py`, không gọi `os.environ` ở nơi khác. Thêm biến thì thêm vào cả `Settings` và `.env.example`.

```bash
# chạy API ở http://127.0.0.1:8000, dừng bằng Ctrl+C
(cd app/backend && PYTHONPATH=src python -m host.main)

# chỉ kiểm tra kết nối trong .env rồi thoát
(cd app/backend && PYTHONPATH=src python -m host.main --check)

# áp một thay đổi vào database dev, dừng ngay khi có lỗi
set -a; source app/.env; set +a
psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f app/db/sql/0002_add_station_status.sql

# sinh lại model sau khi sửa contracts/openapi.yaml (lỗi nếu file chưa có schema nào)
datamodel-codegen --strict-nullable --input app/contracts/openapi.yaml --input-file-type openapi --output-model-type pydantic_v2.BaseModel --target-python-version 3.13 --disable-timestamp --output app/backend/src/api/apigen/models.py

# bắt buộc qua trước khi báo xong, không cần database
(cd app/backend && ruff check . && ruff format --check . && PYTHONPATH=src lint-imports && pytest)
```

`pytest` bỏ qua `tests/test_database.py` khi `.env` chưa có `TEST_DATABASE_URL`. **Sửa routine, repository cha hoặc transaction thì phải chạy có biến này:**

```bash
# database riêng cho test; mỗi test tạo một schema tên ngẫu nhiên rồi xóa schema đó
createdb --template=template0 --locale-provider=icu --icu-locale=vi ev-fleet-db-test
(cd app/backend && pytest)
```

Test của trạm (`tests/test_station_database.py`) cần PostGIS nên dùng biến riêng `TEST_POSTGIS_URL`, trỏ vào database `postgres` của PostgreSQL trên máy. Mỗi lần chạy tạo database `evfleet_tmp_<mã>` rồi xóa chính nó, không đụng tới `ev-fleet-db`. Thiếu biến này thì các test đó bị bỏ qua.

Chưa có: test với Redis thật, typecheck.

## 6. Ranh giới

**Hỏi trước**
- Sửa `db/schema.sql`, thêm file vào `db/sql/`, sửa `contracts/openapi.yaml`, tên hoặc cấu trúc sự kiện `*.v1`.
- Sửa phần xác thực.
- Sửa bảng `ALLOWED` hoặc `.importlinter`.
- Thêm hoặc nâng dependency.

**Không bao giờ**
- Sửa tay `api/apigen/models.py`.
- Đổi database mà không có file trong `db/sql/`, hoặc sửa file `db/sql/` đã áp vào database dùng chung.
- Tạo hoặc sửa bảng từ code Python: không dùng ORM `create_all`, không tự sinh migration từ model, không chạy DDL trong ứng dụng.
- Chạy test vào database có dữ liệu cần giữ.
- Nới quy tắc kiến trúc, bỏ qua hoặc xóa test để qua kiểm tra.

## 7. Dễ sai

**Kỹ thuật**
- psycopg async không chạy với `ProactorEventLoop`, event loop mặc định trên Windows. Khi chạy trên Windows phải dùng `SelectorEventLoop`.
- FastAPI mặc định trả 422 khi request sai. App phải gọi `register_error_handlers` và thêm `RequestIdMiddleware` để có 400 `INVALID_REQUEST`.
- Database có locale `C` thì `ILIKE` không khớp chữ hoa với chữ thường có dấu (`TRẠM` và `trạm`). Tạo database với locale tiếng Việt hoặc `en_US.UTF-8`.
- PostgreSQL không tự đổi `double precision` sang `numeric` khi gọi routine. Trường ứng với tham số `numeric` phải là `Decimal`, không dùng `float`.
- Bắt rồi bỏ qua lỗi bên trong `in_tx()` thì cả transaction bị hủy và `in_tx()` báo `RuntimeError`.
- GraphHopper trả thời gian bằng mili giây và tọa độ `[lng, lat]`, còn tham số `point` nhận `lat,lng`.
- Cổng 8081 là của TileServer GL, 8989 là của GraphHopper. API chạy ở cổng khác, ví dụ 8000.

**Nghiệp vụ**
- Số đang sạc và còn trống của trạm là **mô phỏng**: `station_port_busy` tính từng cổng theo giờ, `station_counts` cộng lại theo trạm (routine nằm ở schema `public`, bảng ở `core`). Số đổi mỗi 10 phút và không lưu vào bảng nào. Có dữ liệu thật thì thay hai function này và bỏ trường `simulated`.
- Giữ chỗ có hạn 15 phút.
- Mỗi `unit_id` chỉ có một giữ chỗ `active`. Chọn chỗ bằng `FOR UPDATE SKIP LOCKED`; hết chỗ trả 409 `SLOT_UNAVAILABLE`.
- Quy tắc sự kiện và proposal giữa backend với agent: xem [CLAUDE.md gốc](../../CLAUDE.md).