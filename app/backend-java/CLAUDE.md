# CLAUDE.md

> Nguyên tắc viết backend bản Java. Phần chung của cả repo nằm ở [CLAUDE.md gốc](../../CLAUDE.md). Bản Python đang chạy nằm ở [app/backend/CLAUDE.md](../backend/CLAUDE.md) — **quy tắc nghiệp vụ, routine và dạng trả về đọc ở file đó**, file này chỉ nói phần riêng của Java.
>
> **Hiện trạng:** khung + **2/21 endpoint** đã chuyển: `GET /wards`, `GET /categories`. Bản Python vẫn là bản phục vụ web cho tới khi đủ 21 endpoint và được duyệt.

## 1. Cấu trúc

```
src/main/java/com/evfleet/
  host/                    Application, Settings, DataSourceConfig, CoreConfig, WebConfig
  api/
    response/              dạng lỗi chung, ApiExceptionHandler
    middleware/            RequestIdFilter
    query/                 AllowedParams, StrictQuery
    controller/<module>/   controller, request, mapper (ward, category)
  core/domain/<module>/    entity, lỗi nghiệp vụ; shared/ dùng chung
  core/application/<module>/  use case, dto, ports; shared/ có lớp cha
  core/infrastructure/
    persistence/           Routines, SpringTransactor
    repositories/<module>/ khai báo routine, không có câu SQL (ward, category)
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

Java 21, Spring Boot 4.2.1, Maven Wrapper. Spring MVC, Bean Validation, Actuator, HikariCP, Spring JDBC (`JdbcClient`), Lettuce (client Redis). Test: JUnit 5, AssertJ, ArchUnit 1.5.1, Testcontainers 2.0.5.

**Không dùng:** JPA, Hibernate, Lombok, WebFlux. Thêm thư viện khác phải hỏi trước.

## 4. Khác bản Python ở đâu

| Việc | Python | Java | Vì sao |
|---|---|---|---|
| Request sai định dạng | 400 `INVALID_REQUEST` | **422** `INVALID_REQUEST` | Quyết định của chủ dự án. Web rẽ nhánh theo `error.code` nên không ảnh hưởng |
| Cổng | 8000 | **8080** | Chạy song song được |

Những chỗ **phải giống** mà dễ quên, đã đối chiếu thật với bản Python:

| Việc | Phải trả |
|---|---|
| Đường dẫn có gạch cuối (`/wards/`) | **307** + `Location` tuyệt đối, giữ nguyên query (`TrailingSlashRedirectFilter`, dựng lại `redirect_slashes` của FastAPI) |
| Đường dẫn lạ | 404 `NOT_FOUND`, message **`"Not Found"`** — tiếng Anh, vì FastAPI trả câu chuẩn của HTTP |
| Sai phương thức | 405 `METHOD_NOT_ALLOWED`, message **`"Method Not Allowed"`**, kèm header `Allow` |
| Vừa sai trường vừa có tham số lạ | Một câu báo lỗi, tên trường đã khai báo **đứng trước**, tham số lạ **đứng sau**: `page, unknown` |
| Ký tự NUL | Cắt ngang mọi kiểm tra khác, câu báo lỗi **không** nêu tên trường nào |
| Thứ tự tên trường trong câu báo lỗi | Đúng thứ tự khai báo của Pydantic. `PageRequest` khai báo `sort_dir`, còn `sort_by` là trường mới của lớp con, nên **`sort_dir` đứng trước `sort_by`**: `page, page_size, search, sort_dir, sort_by, <bộ lọc riêng>` |
| Bộ lọc chuỗi khác `search` | Không cắt khoảng trắng, không đổi chuỗi rỗng thành `null`. `?group=` là lọc theo chuỗi rỗng, không phải bỏ lọc |
| Cache Redis | **Dùng chung** namespace và khóa phiên bản với bản Python (quyết định của chủ dự án) |

Vì dùng chung cache nên **khóa phải giống từng byte**: `evfleet:cache:<namespace>:<phiên bản>:list:<sha256>`, trong đó sha256 bằm chuỗi JSON do `CanonicalJson` sinh ra, phải khớp `model_dump_json()` của Pydantic (đúng thứ tự trường, không khoảng trắng, không escape ký tự tiếng Việt). `WardCacheKeyTest` và `CategoryCacheKeyTest` giữ các chuỗi băm lấy thẳng từ code Python; đổi thứ tự trường là test đỏ.

Mọi thứ còn lại **phải giống hệt**: đường dẫn, tên trường, kiểu, `null` và mảng rỗng, thời gian UTC dạng `...Z`, phân trang, dạng lỗi, transaction, khóa.

## 5. Dễ sai

- **Tham số query lạ phải bị từ chối.** Spring MVC mặc định bỏ qua; bản Python trả lỗi. Mỗi endpoint danh sách phải có `@AllowedParams`.
- **Tham số query nhận dưới dạng `String` rồi tự kiểm trong `PageLimits`**, không dùng annotation của Bean Validation. Hai lý do: phải gom hết các trường sai vào một câu báo lỗi như Pydantic, và tên trường phải đúng như client gửi (`page_size`) chứ không phải tên biến Java (`pageSize`). Bean Validation dùng cho thân request của POST và PUT.
- **JSON là snake_case**, đặt một lần bằng `spring.jackson.property-naming-strategy`. Nhưng `@ModelAttribute` gắn tham số query theo tên thuộc tính Java, **không** theo Jackson: tham số `page_size` phải khai báo `@RequestParam("page_size")` hoặc đặt tên thuộc tính đúng như vậy.
- **MockMvc kiểu `standaloneSetup` không nạp cấu hình Jackson** trong `application.yaml`, nên tên trường ra camelCase (`groupCode`). Test controller phải gắn `JsonConverters.snakeCase()`.
- **Mỗi kết nối phải `SET TIME ZONE 'UTC'`** (`connectionInitSql` của Hikari). Bỏ là thời gian trong `items jsonb[]` lệch múi giờ.
- `items jsonb[]` không map thẳng sang POJO. Đọc bằng `array_to_json(items)::text` rồi cho Jackson đọc một lần.
- PostgreSQL không tự đổi `double precision` sang `numeric`: tham số `numeric` phải truyền `BigDecimal`.
- Database locale `C` làm `ILIKE` không khớp chữ hoa có dấu. Testcontainers phải tạo database với `LOCALE_PROVIDER icu ICU_LOCALE 'vi'`.
- Ô vector MVT là `bytea`, đọc ra `byte[]`, trả với `Content-Type: application/vnd.mapbox-vector-tile`.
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

# đối chiếu trực tiếp với bản Python: chạy cả hai bản trên cùng database rồi
python3 tools/compare_with_python.py http://127.0.0.1:8000 http://127.0.0.1:8080
```

`tools/compare_with_python.py` gọi cùng một request tới hai bản và so từng ký tự (bỏ `request_id`).
Nó chỉ chấp nhận đúng một khác biệt: request sai định dạng thì Python trả 400 còn Java trả 422.
Thêm endpoint mới thì thêm ca vào danh sách `CASES` trong file đó.
