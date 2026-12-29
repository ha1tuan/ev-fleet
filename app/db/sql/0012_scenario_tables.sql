-- Schema sim: kịch bản chạy simulator cho bản đồ — bối cảnh, số xe mỗi loại, số cuốc, vùng,
-- cờ bật/tắt, và các sự kiện xảy ra trong từng khung giờ của một ngày mô phỏng.
-- Để riêng khỏi core: core là dữ liệu nghiệp vụ thật, sim là cấu hình mô phỏng.
-- Bối cảnh và loại sự kiện nằm trong bảng danh mục dùng chung (core.category), không fix cứng
-- trong code: thêm loại mới chỉ cần insert một dòng danh mục.
-- Điều kiện: đã áp 0002 (admin_boundary, station) và 0004 (category_group, category).
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0012');

CREATE SCHEMA IF NOT EXISTS sim;
GRANT USAGE ON SCHEMA sim TO da_ro;

-- LOCAL: chỉ có hiệu lực trong transaction này.
set local search_path = sim, core, public;

-- ============================ HÀM DÙNG CHUNG ============================
-- Kiểm tra một category_id có nằm trong đúng nhóm danh mục hay không.
-- Phải bọc trong function vì Postgres không cho subquery trong check.
-- Giới hạn: check chỉ chạy khi ghi vào bảng kịch bản. Nếu sau này đổi nhóm của một
-- category đã dùng, ràng buộc không được kiểm lại; danh mục vốn không sửa nhóm nên chấp nhận được.
create function sim.category_in_group(p_category_id uuid, p_group_code text)
returns boolean
language sql stable as $$
    select exists (
        select 1
        from core.category c
        join core.category_group g using (category_group_id)
        where c.category_id = p_category_id and g.code = p_group_code
    )
$$;
comment on function sim.category_in_group(uuid, text) is
  'True nếu category_id thuộc category_group có code tương ứng. Dùng trong check của các bảng kịch bản.';

-- ============================ DANH MỤC ============================
-- Vẫn nằm ở core.category vì danh mục là bảng dùng chung của cả dự án.
insert into core.category_group (code, name, description, sort_order) values
  ('scenario_context',    'Bối cảnh kịch bản',     'Nền đứng yên suốt một lần chạy simulator.',        4),
  ('scenario_event_type', 'Loại sự kiện kịch bản', 'Chuyện xảy ra trong một khung giờ của lần chạy.',  5);

insert into core.category (category_group_id, code, name, description, sort_order)
select g.category_group_id, v.code, v.name, v.description, v.sort_order
from core.category_group g
join (values
  ('scenario_context',    'normal_day',    'Ngày thường',        'Nhu cầu rải đều theo ngày.',                       1),
  ('scenario_context',    'morning_peak',  'Giờ cao điểm sáng',  'Nhu cầu dồn vào buổi sáng.',                       2),
  ('scenario_context',    'evening_peak',  'Giờ cao điểm chiều', 'Nhu cầu dồn vào cuối giờ chiều.',                  3),
  ('scenario_context',    'rain',          'Trời mưa',           'Nhu cầu tăng, xe đi chậm hơn, tốn pin hơn.',       4),
  ('scenario_context',    'festival',      'Sự kiện đông người', 'Nhu cầu dồn về một khu vực.',                      5),
  ('scenario_event_type', 'station_down',  'Trạm hỏng',          'Một trạm ngừng phục vụ; cần station_id.',          1),
  ('scenario_event_type', 'demand_surge',  'Nhu cầu đột biến',   'Số cuốc nhân lên trong vùng; cần magnitude.',      2),
  ('scenario_event_type', 'traffic_jam',   'Tắc đường',          'Thời gian đi nhân lên trong vùng; cần magnitude.', 3)
) as v(group_code, code, name, description, sort_order) on v.group_code = g.code;

-- ============================ KỊCH BẢN ============================
-- Một kịch bản mô tả MỘT NGÀY mô phỏng, nên khung giờ của sự kiện mới có nghĩa.
create table sim.scenario (
  scenario_id uuid primary key default gen_random_uuid(),
  code        text not null unique check (code ~ '^[a-z][a-z0-9_]*$'),
  name        text not null check (length(btrim(name)) > 0),
  description text,
  context_id  uuid not null references core.category (category_id),
  trip_count  integer not null check (trip_count >= 0),
  is_active   boolean not null default false,
  created_at  timestamptz not null default now(),
  updated_at  timestamptz not null default now(),
  check (sim.category_in_group(context_id, 'scenario_context'))
);
comment on table sim.scenario is
  'Bộ tham số để chạy simulator cho bản đồ. Mỗi dòng là một ngày mô phỏng.';
comment on column sim.scenario.code is 'Khóa ổn định cho code gọi tới, không đổi khi sửa name.';
comment on column sim.scenario.context_id is 'Bối cảnh của cả lần chạy, trỏ vào nhóm danh mục scenario_context.';
comment on column sim.scenario.trip_count is 'Tổng số cuốc trong cả ngày mô phỏng; simulator tự rải theo bối cảnh và sự kiện.';
comment on column sim.scenario.is_active is 'Có dùng kịch bản này hay không. Nhiều kịch bản cùng bật được; nơi gọi tự chọn.';

-- Số xe theo từng loại: mỗi loại một dòng, loại xe lấy từ nhóm danh mục vehicle_type.
create table sim.scenario_vehicle_count (
  scenario_id     uuid not null references sim.scenario (scenario_id) on delete cascade,
  vehicle_type_id uuid not null references core.category (category_id),
  vehicle_count   integer not null check (vehicle_count >= 0),
  primary key (scenario_id, vehicle_type_id),
  check (sim.category_in_group(vehicle_type_id, 'vehicle_type'))
);
comment on table sim.scenario_vehicle_count is
  'Số xe mỗi loại của một kịch bản. Thêm loại xe mới vào danh mục là dùng được ngay.';

-- Vùng áp dụng: các xã/phường trong core.admin_boundary. Không có dòng nào nghĩa là cả Hà Nội.
create table sim.scenario_ward (
  scenario_id uuid not null references sim.scenario (scenario_id) on delete cascade,
  ward_id     uuid not null references core.admin_boundary (ward_id),
  primary key (scenario_id, ward_id)
);
comment on table sim.scenario_ward is
  'Vùng của kịch bản. Không có dòng nào nghĩa là áp dụng cho cả thành phố.';

-- ============================ SỰ KIỆN TRONG KỊCH BẢN ============================
-- Gắn theo khung giờ trong ngày (giờ Hà Nội), không phải số phút kể từ lúc bắt đầu.
-- Khung giờ vắt qua nửa đêm thì tách thành hai sự kiện.
create table sim.scenario_event (
  scenario_event_id uuid primary key default gen_random_uuid(),
  scenario_id       uuid not null references sim.scenario (scenario_id) on delete cascade,
  event_type_id     uuid not null references core.category (category_id),
  name              text,
  starts_at         time not null,
  ends_at           time not null,
  station_id        uuid references core.station (station_id),
  magnitude         numeric check (magnitude > 0),
  params            jsonb not null default '{}'::jsonb,
  is_active         boolean not null default true,
  check (starts_at < ends_at),
  check (sim.category_in_group(event_type_id, 'scenario_event_type'))
);
comment on table sim.scenario_event is
  'Sự kiện xảy ra trong một khung giờ của kịch bản. Loại sự kiện mở nên tham số riêng nằm trong params.';
comment on column sim.scenario_event.station_id is 'Trạm bị nhắm tới, dùng cho station_down; null với loại khác.';
comment on column sim.scenario_event.magnitude is 'Hệ số nhân: số cuốc với demand_surge, thời gian đi với traffic_jam.';
comment on column sim.scenario_event.params is 'Tham số riêng của từng loại sự kiện, cho loại thêm sau này.';

-- Vùng của một sự kiện, dùng cho demand_surge và traffic_jam.
-- Không có dòng nào nghĩa là áp dụng cho toàn bộ vùng của kịch bản.
create table sim.scenario_event_ward (
  scenario_event_id uuid not null references sim.scenario_event (scenario_event_id) on delete cascade,
  ward_id           uuid not null references core.admin_boundary (ward_id),
  primary key (scenario_event_id, ward_id)
);
comment on table sim.scenario_event_ward is
  'Vùng của một sự kiện. Không có dòng nào nghĩa là theo vùng của kịch bản.';

-- ============================ INDEX ============================
create index scenario_active_idx          on sim.scenario (is_active) where is_active;
create index scenario_context_idx         on sim.scenario (context_id);
create index scenario_ward_ward_idx       on sim.scenario_ward (ward_id);
create index scenario_event_scenario_idx  on sim.scenario_event (scenario_id, starts_at);
create index scenario_event_type_idx      on sim.scenario_event (event_type_id);
create index scenario_event_station_idx   on sim.scenario_event (station_id) where station_id is not null;
create index scenario_event_ward_ward_idx on sim.scenario_event_ward (ward_id);

-- ============================ QUYỀN ============================
grant select on sim.scenario, sim.scenario_vehicle_count, sim.scenario_ward,
                sim.scenario_event, sim.scenario_event_ward
  to da_ro;
COMMIT;
