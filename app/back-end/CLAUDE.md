# CLAUDE.md

> Nguyên tắc viết backend. Phần chung của cả repo nằm ở [CLAUDE.md gốc](../../CLAUDE.md), quy tắc database, routine và phân trang nằm ở [app/db/CLAUDE.md](../db/CLAUDE.md).
>
> **Hiện trạng:** đây là **bản duy nhất** của API, đủ 21 endpoint: `GET /wards`, `GET /categories`, cả bảy endpoint của `/stations`, 11 endpoint của `/scenarios` (6) và `/scenario-events` (5), và `GET /routes`. Bản Python (`app/backend/`) đã bị xóa sau khi đối chiếu 264 request không còn lệch thật nào; muốn xem lại thì lấy từ lịch sử git (commit cuối còn bản Python: `c0568bc`).

## 1. Cấu trúc

```
src/main/java/com/evfleet/
  host/                    Application, Settings, DataSourceConfig, CoreConfig, WebConfig
  api/
    response/              dạng lỗi chung, ApiExceptionHandler
    middleware/            RequestIdFilter
    query/                 AllowedParams, StrictQuery
    controller/<module>/   controller, request, mapper (ward, category, station, scenario, routing)
    controller/shared/     ApiPaths, PageLimits, BodyFields, IdResponse
  core/domain/<module>/    entity, lỗi nghiệp vụ; shared/ dùng chung (station: Tiles, Simulation)
  core/application/<module>/  use case, dto, ports; shared/ có lớp cha (ReadService, CrudService)
  core/infrastructure/
    persistence/           Routines, SpringTransactor, ConstraintErrors
    repositories/<module>/ khai báo routine, không có câu SQL (ward, category, station, scenario)
                           (`routing` không có repository: dữ liệu lấy từ GraphHopper, không từ database)
    services/geo/          H3CellIndexer — nơi duy nhất import com.uber:h3
    services/graphhopper/  GraphHopperEngine — nơi duy nhất gọi HTTP ra ngoài
    cache/                 JsonCodec, MemoryCache, RedisCache
src/test/java/com/evfleet/
  arch/                    ArchUnit
  testsupport/             EvFleetDatabase (Testcontainers), ProbeController, JsonConverters
```

## 2. Chiều phụ thuộc

`host` → `api`, `infrastructure` → `application` → `domain`.

- **`core.domain` và `core.application` không được import Spring**, cũng không import jakarta, Jackson, slf4j, Hikari. Test `ArchitectureTest` chặn việc này.
- `api` và `core.infrastructure` không import nhau, chỉ gặp nhau qua interface trong `core.application.shared.ports`.
- `core` **không có annotation của Spring**: không `@Component`, không `@Service`, không `@Repository`. Nối dây tay trong [CoreConfig](src/main/java/com/evfleet/host/CoreConfig.java). `@SpringBootApplication` chỉ quét `com.evfleet.host` và `com.evfleet.api`.

## 3. Công nghệ

Java 21, Spring Boot 4.2.1, Maven Wrapper. Spring MVC, Bean Validation, Actuator, HikariCP, Spring JDBC (`JdbcClient`), Lettuce (client Redis), `com.uber:h3` (database không có extension H3 nên backend tự tính ô rồi truyền xuống). Test: JUnit 5, AssertJ, ArchUnit 1.5.1, Testcontainers 2.0.5.

**Không dùng:** JPA, Hibernate, Lombok, WebFlux. Thêm thư viện khác phải hỏi trước.

## 3a. Quy ước API (giữ từ bản Python, web đang dựa vào)

**Dạng trả về.** Không bọc thêm `success` hay `data`, client phân biệt bằng mã HTTP.

| API | Mã | Nội dung |
|---|---|---|
| Danh sách | 200 | `{"items", "page", "page_size", "total"}`, `items` là `<Tên>ListItem` |
| Chi tiết | 200 | `<Tên>Detail`, đầy đủ trường |
| Thêm | 201 | `{"id"}` |
| Sửa, xóa | 200 | `{"id"}` |

Class một dòng trong danh sách và class chi tiết là **hai class riêng**.

**Request.** Mỗi endpoint một class riêng, nhất là POST và PUT; POST và PUT của cùng tài nguyên dùng
hai class. Chỉ khai trường client được phép gửi, trường thừa bị từ chối. Class request chỉ kiểm tra
định dạng — quy tắc nghiệp vụ đặt trong `core.domain`.

**DTO.** Dữ liệu qua mỗi ranh giới phải có class riêng, không truyền `Map` thô: request ở
`api/controller/<module>/`, DTO của use case ở `core/application/<module>/`, DTO của dịch vụ ngoài ở
`core/infrastructure/services/<dịch vụ>/`. Không đưa entity ra tầng `api`; đổi qua lại trong `mapper`.
Dịch vụ ngoài trả dữ liệu sai dạng thì báo lỗi nghiệp vụ, không để thành 500 `INTERNAL`.

**Lỗi và log.** Khai `XxxException` trong `core.domain`, nối với mã HTTP trong `ApiExceptionHandler`.
Lỗi không khai báo trả 500 `INTERNAL`, chi tiết chỉ ghi log. Mọi dòng log kèm `request_id`.

**Cache.** Tắt theo mặc định; bật bằng `cacheNamespace` và `cacheTtl` ở service, áp dụng cho danh
sách và chi tiết. Ghi qua lớp cha thì cache tự làm mới sau commit. Redis lỗi thì đọc thẳng database.
Sửa database bằng `psql` không làm mới cache. Không cache giữ chỗ, số chỗ trống và dữ liệu phụ thuộc
người đang đăng nhập.

**Module:** `category ward h3grid hitl routing demand station dispatch scorecard planning scenario`.
Dùng cùng tên thư mục ở mọi tầng; chỉ tạo thư mục ở `api` và `infrastructure` khi module cần tới.

## 3b. Lỗi của bản Python đã biết, **cố ý giữ nguyên**

Thêm một sự kiện vào `scenario_id` không tồn tại trả **500 INTERNAL** ở cả hai bản: khóa ngoại
`scenario_event_scenario_id_fkey` do PostgreSQL tự đặt tên nên không có trong bảng
`constraint_errors` của bản Python, và bản Java giữ đúng bảng đó. Đáng lẽ phải là 400 hoặc 404.
Sửa thì phải sửa **cả hai bản cùng lúc**, nếu không `compare_with_python.py` sẽ báo lệch.

## 4. Khác bản Python cũ ở đâu

| Việc | Python (đã xóa) | Hiện nay | Vì sao |
|---|---|---|---|
| Request sai định dạng | 400 `INVALID_REQUEST` | **422** `INVALID_REQUEST` | Quyết định của chủ dự án. Web rẽ nhánh theo `error.code` nên không ảnh hưởng |
| Cổng | 8000 | **8080** | Hồi còn hai bản thì chạy song song được |

Những chỗ **phải giống** mà dễ quên, đã đối chiếu thật với bản Python (**đừng đổi nếu chưa hỏi**:
web đang dựa vào từng dòng dưới đây):

| Việc | Phải trả |
|---|---|
| Đường dẫn có gạch cuối (`/wards/`) | **307** + `Location` tuyệt đối, giữ nguyên query (`TrailingSlashRedirectFilter`, dựng lại `redirect_slashes` của FastAPI) |
| Đường dẫn lạ | 404 `NOT_FOUND`, message **`"Not Found"`** — tiếng Anh, vì FastAPI trả câu chuẩn của HTTP |
| Sai phương thức | 405 `METHOD_NOT_ALLOWED`, message **`"Method Not Allowed"`**, kèm header `Allow` |
| Vừa sai trường vừa có tham số lạ | Một câu báo lỗi, tên trường đã khai báo **đứng trước**, tham số lạ **đứng sau**: `page, unknown` |
| Ký tự NUL | Cắt ngang mọi kiểm tra khác, câu báo lỗi **không** nêu tên trường nào |
| Thứ tự tên trường trong câu báo lỗi | Đúng thứ tự khai báo của Pydantic. `PageRequest` khai báo `sort_dir`, còn `sort_by` là trường mới của lớp con, nên **`sort_dir` đứng trước `sort_by`**: `page, page_size, search, sort_dir, sort_by, <bộ lọc riêng>` |
| Bộ lọc chuỗi khác `search` | Không cắt khoảng trắng, không đổi chuỗi rỗng thành `null`. `?group=` là lọc theo chuỗi rỗng, không phải bỏ lọc |
| Tham số dạng danh sách | Phần tử sai thì tên trường kèm **chỉ số**: `categories.0`, `categories.1` |
| Tham số `true`/`false` | Nhận đúng những chuỗi Pydantic nhận: `true false 1 0 yes no on off t f y n`, không phân biệt hoa thường. `2` là sai |
| Luật liên trường | Chạy **sau** và chỉ khi mọi trường đều đúng. Khi nó báo lỗi thì câu báo lỗi **không nêu tên trường nào** (ví dụ thiếu một nửa `near_lat`/`near_lng`) |
| Lỗi nghiệp vụ có mã HTTP riêng | **400** kèm mã riêng, không phải 422. Ví dụ `TILE_OUT_OF_RANGE`. Dùng `BadRequestException` trong `core.domain.shared` |
| Ô vector | 200 kể cả khi rỗng (`Content-Length: 0`), `Content-Type: application/vnd.mapbox-vector-tile`, `Cache-Control: private, max-age=<giây tới mốc 10 phút>` |
| Cache Redis | **Dùng chung** namespace và khóa phiên bản với bản Python (quyết định của chủ dự án) |
| Ô H3 khi ghi | Tính lại từ `lat`/`lng` ở backend, **bỏ qua giá trị client gửi**. Bản Python dùng h3 4.5.1, `com.uber:h3` 4.6.0 cùng chuẩn H3 v4 nên ra cùng chuỗi ô |
| Trạm sạc vừa tạo | Tạo sẵn **một trụ** và đủ `port_count` cổng, nếu không trạm sẽ không khớp bộ lọc `charging_car`. Điểm đổi pin: một tủ và đủ `slot_count` ngăn |
| Xóa trạm | **Xóa mềm**: bản ghi còn, `deleted_on` và `deleted_by` được đặt, trạm biến mất khỏi danh sách, chi tiết và ô vector. Xóa lần hai trả 404 |
| Xóa kịch bản | **Xóa thật**, kéo theo mọi sự kiện của nó (`on delete cascade`) |
| Tham số query gửi hai lần | Lấy giá trị **cuối** (`StrictQuery.last`). Spring mặc định nối chúng bằng dấu phẩy (`"1,2"`) rồi báo sai định dạng |
| Số trong toạ độ | Theo dạng `float()` của Python, **không** theo `Double.parseDouble`: nhận `nan`, `inf`, `2_1.0`; từ chối `21.0d`, `0x1p3`. `nan` và `inf` lọt qua rồi bị khoảng từ chối, nên câu báo lỗi nêu `start.lat` chứ không phải `start` |
| Toạ độ sai | Sai dạng thì báo `start`; đúng dạng nhưng ngoài khoảng thì báo `start.lat` hoặc `start.lng` |
| Điểm ngoài vùng bản đồ Hà Nội | **400** `ROUTE_POINT_OUT_OF_BOUNDS` — do GraphHopper phán, không chép khung bao vào code |
| Không có đường nối hai điểm | **422** `ROUTE_NOT_FOUND`, không phải 404: tài nguyên `/routes` có tồn tại |
| GraphHopper không phản hồi | **503** `ROUTE_ENGINE_UNAVAILABLE`, không phải 500 |
| Lỗi 500 | Câu chữ phải giống hệt: `"Hệ thống gặp lỗi, vui lòng thử lại sau."` (`MessagesTest` giữ) |
| Tên ràng buộc chưa khai báo | Giữ nguyên **500 INTERNAL** như bản Python, không tự đoán một mã lỗi khác. Thêm tên vào bảng `ConstraintErrors` của một bản là hai bản lệch nhau |

Vì dùng chung cache nên **khóa phải giống từng byte**: `evfleet:cache:<namespace>:<phiên bản>:list:<sha256>`, trong đó sha256 bằm chuỗi JSON do `CanonicalJson` sinh ra, phải khớp `model_dump_json()` của Pydantic (đúng thứ tự trường, không khoảng trắng, không escape ký tự tiếng Việt). `WardCacheKeyTest` và `CategoryCacheKeyTest` giữ các chuỗi băm lấy thẳng từ code Python; đổi thứ tự trường là test đỏ.

Mọi thứ còn lại **phải giống hệt**: đường dẫn, tên trường, kiểu, `null` và mảng rỗng, thời gian UTC dạng `...Z`, phân trang, dạng lỗi, transaction, khóa.

## 5. Dễ sai

- **Tham số query lạ phải bị từ chối.** Spring MVC mặc định bỏ qua; bản Python trả lỗi. Mỗi endpoint danh sách phải có `@AllowedParams`.
- **Tham số query nhận dưới dạng `String` rồi tự kiểm trong `PageLimits`**, không dùng annotation của Bean Validation. Hai lý do: phải gom hết các trường sai vào một câu báo lỗi như Pydantic, và tên trường phải đúng như client gửi (`page_size`) chứ không phải tên biến Java (`pageSize`). Bean Validation dùng cho thân request của POST và PUT.
- **JSON là snake_case**, đặt một lần bằng `spring.jackson.property-naming-strategy`. Nhưng `@ModelAttribute` gắn tham số query theo tên thuộc tính Java, **không** theo Jackson: tham số `page_size` phải khai báo `@RequestParam("page_size")` hoặc đặt tên thuộc tính đúng như vậy.
- **MockMvc kiểu `standaloneSetup` không nạp cấu hình Jackson** trong `application.yaml`, nên tên trường ra camelCase (`groupCode`). Test controller phải gắn `JsonConverters.snakeCase()`. `setMessageConverters` **thay hết** bộ mặc định, nên endpoint trả `byte[]` phải dùng `JsonConverters.jsonAndBytes()`.
- **Tham số `text[]` của PostgreSQL không nhận thẳng `List` hay `String[]`.** `Routines` bọc thành `ARRAY[:key]::text[]`; Spring JDBC bung `:key` của một `Collection` thành `?, ?, ?` nên vẫn là tham số chứ không ghép chuỗi.
- **Tên trạm trong database lưu dạng NFD**, chuỗi NFC viết trong mã nguồn Java sẽ không bằng. Test phải chuẩn hóa bằng `java.text.Normalizer`.
- **Jackson 3 không có `WRITE_DATES_AS_TIMESTAMPS`** và ghi `Instant` theo ISO-8601 (`...Z`) sẵn, không cần cấu hình.
- **Mỗi lớp test tích hợp một database riêng** (`EvFleetDatabase.url("station")`). Dùng chung thì các lớp giẫm nhau: lớp này xóa sạch `core.category` làm bộ lọc `categories` của trạm hết mã hợp lệ, lớp kia xóa sạch `core.admin_boundary` thì vướng khóa ngoại của `core.station`.
- **Mỗi kết nối phải `SET TIME ZONE 'UTC'`** (`connectionInitSql` của Hikari). Bỏ là thời gian trong `items jsonb[]` lệch múi giờ.
- `items jsonb[]` không map thẳng sang POJO. Đọc bằng `array_to_json(items)::text` rồi cho Jackson đọc một lần.
- PostgreSQL không tự đổi `double precision` sang `numeric`: tham số `numeric` phải truyền `BigDecimal`.
- Database locale `C` làm `ILIKE` không khớp chữ hoa có dấu. Testcontainers phải tạo database với `LOCALE_PROVIDER icu ICU_LOCALE 'vi'`.
- Ô vector MVT là `bytea`, đọc ra `byte[]`, trả với `Content-Type: application/vnd.mapbox-vector-tile`.
- **Chuỗi Java là `varchar`, PostgreSQL không tự đổi sang `jsonb`.** Tham số `jsonb` (`vehicle_counts`, `params`) phải bọc `Routines.json(...)` để thành `(:key)::jsonb`. Bản Python không vướng vì psycopg gửi chuỗi dưới kiểu `unknown`, kiểu PostgreSQL ép được sang bất kỳ kiểu nào.
- **Mảng rỗng không có phần tử nào để đoán kiểu.** `ward_ids` rỗng là hợp lệ, nên tham số mảng phải khai `Routines.array(values, "uuid")`; mảng rỗng được viết thẳng `ARRAY[]::uuid[]` và **không** truyền tham số nào.
- **Pydantic phân biệt "không khai mặc định" với "mặc định là null".** `magnitude: float | None = Field(gt=0)` là **bắt buộc có mặt** nhưng được phép `null`, nên thân rỗng vẫn báo tên `magnitude`. Dùng `nullableDecimalAbove` chứ không phải `optionalDecimalAbove`.
- **Ký tự NUL trong thân request** cắt ngang mọi kiểm tra khác và câu báo lỗi **không nêu tên trường nào** (`BodyFields.rejectNul`). Trước đây chỉ tham số query mới chặn NUL.
- **Khai báo lại một trường của lớp cha thì Pydantic giữ nguyên vị trí cũ.** Vì thế thứ tự báo lỗi của `/scenario-events` là `page, page_size, search, sort_dir, scenario_id, sort_by` — `scenario_id` đứng **giữa** `sort_dir` và `sort_by`, còn trong DTO (và do đó trong khóa cache) thì `scenario_id` đứng **cuối**. Hai thứ tự này khác nhau.
- **Thân request không phân biệt được "thiếu trường" với "trường bằng null" nếu dùng record Java.** Pydantic phân biệt được, nên controller ghi đọc `JsonNode` từng trường qua `BodyFields` rồi gom tên trường sai lại một câu, kèm tên trường lạ xếp sau.
- **Procedure nhận `INOUT p_id uuid`**: truyền `null` nghĩa là "sinh mới", nhận lại `null` nghĩa là "không tìm thấy". `Routines.procedure` trả `Optional<UUID>`; repository đổi `Optional.empty()` thành `StationNotFoundException`.
- **Test ghi phải có database riêng** (`station_write`, `scenario`), không dùng chung với test đọc: thêm bản ghi mới là các khẳng định "đúng tám trạm của file mẫu" bên lớp đọc hỏng ngay.
- **Không bao giờ đối chiếu đường thành công của POST, PUT, DELETE với database thật của máy** — nó có hơn tám nghìn trạm thật. `compare_with_python.py` chỉ thêm ca ghi bị từ chối trước khi chạm database; đường thành công do `StationWriteDatabaseTest` khẳng định trên bản sao Testcontainers.
- **GraphHopper đảo thứ tự hai trục**: từng điểm là `[kinh độ, vĩ độ]`, còn `bbox` là `[min_lng, min_lat, max_lng, max_lat]`. Thời gian trả bằng **mili giây**. `GraphHopperMapperTest` giữ cả hai chỗ đảo này.
- **Tên trường JSON của GraphHopper khai thẳng bằng `@JsonProperty`** (`point_index`), không dựa vào chiến lược snake_case chung: dạng JSON đó là của GraphHopper, không phải của ta, nên không được phụ thuộc cấu hình của ta.
- **400 của GraphHopper thuộc về ai mới là điều quan trọng.** Thuộc về điểm đi (`point_index` 0) hoặc không hiểu lý do thì **ném** `ROUTE_ENGINE_UNAVAILABLE`; thuộc về đích thì trả lý do ở đúng vị trí của đích đó, các đích khác vẫn dùng được.
- **Engine nhận nhiều đích** vì `dispatch` sẽ cần quãng đường thật cho từng trạm trong `options`; GraphHopper mã nguồn mở không có Matrix API nên mỗi đích một request, nhiều nhất bốn request một lúc.
- **Tìm đường không cache**: bước này cốt để quan sát engine, cache sẽ giấu mất độ trễ thật. Vì thế `RouteService` không kế thừa `ReadService`.
- `DATABASE_URL` trong `app/.env` là dạng libpq (`postgresql://...`), phải đổi sang dạng JDBC — xem [DatabaseUrl](src/main/java/com/evfleet/host/DatabaseUrl.java). Hai bản dùng chung một biến, không khai báo hai lần.

## 6. Lệnh

Chạy từ thư mục này. Trên Windows dùng Git Bash, `./mvnw` vẫn chạy được (hoặc `mvnw.cmd`).

```bash
# API ở http://127.0.0.1:8080
./mvnw spring-boot:run

# chỉ kiểm tra cấu hình và kết nối database rồi thoát
./mvnw spring-boot:run -Dspring-boot.run.arguments=--check

# bắt buộc qua trước khi báo xong. Test tích hợp cần Docker; không có Docker thì bị bỏ qua
./mvnw -B test

# chạy trong Docker (không bắt buộc; cần DATABASE_URL_DOCKER trong app/.env)
(cd .. && docker compose --profile api up -d --build)
docker logs -f evfleet-api
```

## 7. Docker và CI

[Dockerfile](Dockerfile) hai tầng: tầng build có JDK 21 + Maven Wrapper, tầng chạy chỉ có JRE
(ảnh 529 MB). Jar tách bằng `-Djarmode=tools ... extract --layers` nên sửa `src/` thì chỉ lớp
`application` dựng lại. Chạy bằng user `evfleet`, không phải root.

- **`SERVER_ADDRESS=0.0.0.0` là bắt buộc trong container** (đặt sẵn trong Dockerfile).
  `application.yaml` để `server.address: 127.0.0.1` vì trên máy chưa có đăng nhập; trong container
  thì 127.0.0.1 là chính container nên không ai gọi vào được. Cổng vẫn chỉ mở ra `127.0.0.1` của
  máy, khai ở `ports` trong `docker-compose.yml`.
- **Tên lớp sau khi extract không có tiền tố tên jar**: `/layers/application`, `/layers/dependencies`,
  **không phải** `/layers/backend/application`. Lớp `spring-boot-loader` rỗng vì Spring Boot 4 dùng
  jarmode tools. Jar trong `application/` tham chiếu `lib/` của `dependencies/` nên phải chép cả
  hai vào **cùng một thư mục**.
- **`DATABASE_URL` trong container phải khác.** PostgreSQL nằm trên máy, không trong Docker, nên
  compose đọc biến riêng `DATABASE_URL_DOCKER` (`host.docker.internal` thay cho `127.0.0.1`, kèm
  `extra_hosts: host-gateway`). Redis và GraphHopper thì gọi theo tên service.
  **PostgreSQL trên máy phải cho phép kết nối từ mạng Docker** (`listen_addresses` và `pg_hba.conf`);
  bản mặc định chỉ nghe `127.0.0.1` nên container báo "Connection refused".
- **Không viết `${BIEN:?...}` trong compose.** Compose đọc cả file kể cả khi không bật profile, nên
  biến thiếu sẽ chặn luôn `docker compose up -d` của người chỉ cần Redis và bản đồ.
- **Test không chạy lúc build ảnh**: test tích hợp cần Docker, mà trong lúc build ảnh thì không có
  Docker. CI chạy test ở job riêng.
- `HEALTHCHECK` gọi `/actuator/health/readiness` (gồm cả kết nối database) nên chỉ xanh khi API
  thật sự dùng được; nó đọc `SERVER_PORT` để còn đúng khi chạy ảnh ở cổng khác. Ảnh JRE không có
  sẵn `curl`, phải cài thêm.
- **Đường dẫn có tiền tố `/api/v1`** (`ApiPaths.V1`). Thử ảnh bằng `/wards` sẽ ra 404 đúng luật.

CI: [.github/workflows/ci.yml](../../.github/workflows/ci.yml). Job `back-end` chạy
`./mvnw -B test` (máy ảo GitHub có Docker nên test Testcontainers chạy thật, không bị bỏ qua);
job `api-image` chỉ dựng ảnh để biết Dockerfile còn build được, không đẩy lên registry nào.

## 8. Đối chiếu với bản Python (đã xong, giữ để tra lại)

`tools/compare_with_python.py` gọi cùng một request tới hai bản và so từng ký tự (bỏ `request_id`).
Nó chỉ chấp nhận đúng một khác biệt: request sai định dạng thì Python trả 400 còn bản này trả 422.

**Kết quả lần cuối, ngay trước khi xóa bản Python** (đủ 21 endpoint, có cả GraphHopper ở cổng 8989):
**264 request — 105 khớp hoàn toàn, 159 chỉ khác mã 400/422 theo đúng chủ ý, 0 lệch thật.** Database
dev trước và sau đều là 8555 trạm, 0 kịch bản, 0 sự kiện.

Script vẫn chạy được, nhưng phải dựng lại bản Python trước:
`git checkout c0568bc -- app/backend` rồi cài môi trường Python theo README của commit đó. Thêm
endpoint mới thì thêm ca vào danh sách `CASES` — mỗi ca là một chuỗi đường dẫn (GET) hoặc bộ
`(phương thức, đường dẫn, thân)`.
