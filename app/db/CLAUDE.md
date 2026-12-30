# CLAUDE.md

> Quy tắc về database. Phần chung của cả repo nằm ở [CLAUDE.md gốc](../../CLAUDE.md), phần riêng của
> API nằm ở [app/back-end/CLAUDE.md](../back-end/CLAUDE.md).
>
> File này tách ra từ `app/backend/CLAUDE.md` (bản Python) khi bản Python bị xóa: quy tắc ở đây là
> của database, không phụ thuộc ngôn ngữ viết API.

## 1. Cấu trúc

```
db/
  schema.sql                     bảng, function, procedure mới nhất, dùng để tạo database mới
  sql/NNNN_<mô_tả>.sql           từng thay đổi, dùng để nâng cấp database đang có
  seed/NN_<tên>.sql              dữ liệu ban đầu (ranh giới hành chính, mẫu xe, xe)
  init-local.sh                  áp lần lượt mọi file trong sql/ vào DATABASE_URL
```

Schema: `core` (dữ liệu nghiệp vụ), `sim` (kịch bản mô phỏng), `public` (function tính số mô phỏng,
PostGIS). Database phải có **PostGIS** và locale **ICU `vi`** — locale `C` làm `ILIKE` không khớp chữ
hoa có dấu (`TRẠM` với `trạm`).

## 2. DB first

Đổi database trước, sửa code sau. `db/schema.sql` là nguồn duy nhất của cấu trúc bảng; tên và kiểu
trong code phải khớp schema.

**Mọi thay đổi database phải có file trong `db/sql/`:** bảng, cột, ràng buộc, index, function,
procedure và cả sửa dữ liệu có sẵn.

- Tên file `NNNN_<mô_tả>.sql`, số tăng dần, mỗi file một thay đổi.
- File đã áp vào database dùng chung thì **không sửa, không xóa**. Sai thì viết file mới.
- Mỗi file chạy trong một transaction và ghi số của mình vào `schema_migrations`, nên chạy lại lần
  hai sẽ báo lỗi và không đổi gì.
- `schema.sql` mới gộp tới `0001`. Từ `0002` tới `0016` **chưa gộp**: database mới tạo bằng
  `init-local.sh` (áp lần lượt `sql/`) nên không dùng tới `schema.sql`; gộp thêm vào `schema.sql`
  sẽ làm database mới áp hai lần.
- Thêm cột `NOT NULL` vào bảng đã có dữ liệu: phải có `DEFAULT`, hoặc điền dữ liệu trước rồi mới
  đặt `NOT NULL`.
- Lệnh làm mất dữ liệu (`DROP`, `DELETE`, thu hẹp kiểu) **phải hỏi trước**.

```sql
-- db/sql/0017_vi_du.sql
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0017');

ALTER TABLE core.station ADD COLUMN note text;
COMMIT;
```

**Không tạo hay sửa bảng từ code:** không ORM `create_all`, không tự sinh migration từ model, không
chạy DDL trong ứng dụng.

## 3. Function và procedure

**Mọi API đọc và ghi database qua routine**, kể cả danh sách và chi tiết. Repository không viết
`SELECT`, `INSERT`, `UPDATE`, `DELETE`.

| API | Routine | Trả về |
|---|---|---|
| Danh sách | `FUNCTION station_list` | một dòng: `total bigint`, `items jsonb[]` |
| Chi tiết | `FUNCTION station_get(p_id)` | `TABLE (...)`, không có dòng là không tìm thấy |
| Thêm, sửa, xóa | `PROCEDURE station_create`, `station_update`, `station_delete` | `INOUT p_id uuid`, `NULL` là không tìm thấy |

- Tham số tên `p_<trường>`, khớp từng trường của DTO. Khi thêm, `p_id` truyền vào là `NULL`,
  database sinh uuid.
- Routine **không** `COMMIT` hay `ROLLBACK`. Use case mở transaction.
- Routine chỉ đọc và ghi dữ liệu. Quy tắc nghiệp vụ nằm trong `core.domain`.
- Routine của module nào chỉ **ghi** bảng của module đó. Đọc thì được `JOIN` bảng module khác.
  Chưa có công cụ kiểm tra, phải xem khi review.
- Đổi danh sách tham số thì `DROP` rồi tạo lại trong cùng một file: `CREATE OR REPLACE` sẽ tạo thêm
  routine trùng tên.
- Tên routine và tham số được khẳng định bằng test tích hợp (Testcontainers) của từng module.

## 4. Lấy danh sách

Áp dụng cho mọi `GET` trả nhiều dòng.

- **Luôn phân trang:** `page` từ 1, `page_size` mặc định 20, tối đa 100. Không có endpoint trả hết.
- Không có dữ liệu thì trả 200 với `items: []`, không trả 404.
- **Function `<module>_list`:**
  - Khóa trong `jsonb_build_object` trùng tên trường của DTO một dòng. Lấy dữ liệu liên quan bằng `JOIN`.
  - **Giá trị luôn truyền bằng `USING`.** Tên cột và chiều sắp xếp lấy từ `CASE`, không ghép tham số
    vào chuỗi SQL.
  - Chỉ thêm điều kiện khi tham số khác `NULL`. Bộ lọc có `DEFAULT NULL`.
  - `ORDER BY` luôn kết thúc bằng `id`, để dòng không bị lặp hoặc sót giữa các trang.
  - Câu đếm `total` dùng chung `v_where` với câu lấy dữ liệu.
  - Tìm bằng `ILIKE` phải dùng `escape_like(p_search)`.
- **Index:** cột hay lọc hoặc sắp xếp trên bảng lớn phải có index, thêm qua `db/sql/`.
- **Bảng tăng liên tục** (sự kiện, log, lịch sử): phân trang bằng con trỏ `(created_at, id)`, không
  `OFFSET`, không trả `total`; response là `{"items", "next_cursor"}`. Chưa có loại này.

## 5. Quy trình thay đổi database

1. Viết file mới trong `db/sql/`.
2. Cập nhật `db/schema.sql` cho khớp (nếu đổi cấu trúc), kèm số của file mới.
3. Áp file vào database dev: `psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f app/db/sql/00NN_*.sql`.
4. Sửa repository, rồi entity và use case nếu bị ảnh hưởng.
5. Kiểm tra: database tạo từ `schema.sql` và database cũ sau khi chạy file mới phải cùng cấu trúc.

## 6. Nghiệp vụ dễ sai

- Số đang sạc và còn trống của trạm là **mô phỏng**: `station_port_busy` tính từng cổng theo giờ,
  `station_counts` cộng lại theo trạm (routine ở schema `public`, bảng ở `core`). Số đổi mỗi 10 phút
  và **không lưu vào bảng nào**. Có dữ liệu thật thì thay hai function này và bỏ trường `simulated`.
- Giữ chỗ có hạn 15 phút. Mỗi `unit_id` chỉ có một giữ chỗ `active`; chọn chỗ bằng
  `FOR UPDATE SKIP LOCKED`, hết chỗ trả 409 `SLOT_UNAVAILABLE`. Chưa có code.
- Xóa trạm là **xóa mềm** (`deleted_on`, `deleted_by`). Xóa kịch bản là **xóa thật**, kéo theo mọi
  sự kiện của nó (`on delete cascade`).
- PostgreSQL không tự đổi `double precision` sang `numeric`: tham số `numeric` phải truyền đúng kiểu.
- Tên trạm trong database lưu dạng **NFD**, chuỗi NFC viết trong mã nguồn sẽ không bằng.

## 7. Ranh giới

**Hỏi trước:** sửa `schema.sql`, thêm file vào `db/sql/`, đổi tên hoặc cấu trúc sự kiện `*.v1`.

**Không bao giờ:** đổi database mà không có file trong `db/sql/`; sửa file `db/sql/` đã áp vào
database dùng chung; chạy test vào database có dữ liệu cần giữ.
