-- Hai bảng danh mục dùng chung: category_group là loại danh mục, category là các mục bên trong.
-- Điều kiện: đã có schema core.
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0004');

-- LOCAL: chỉ có hiệu lực trong transaction này.
set local search_path = core, public;

create table core.category_group (
  category_group_id uuid primary key default gen_random_uuid(),
  code              text not null unique check (code ~ '^[a-z][a-z0-9_]*$'),
  name              text not null check (length(btrim(name)) > 0),
  description       text,
  sort_order        smallint not null default 0,
  is_active         boolean not null default true
);
comment on table core.category_group is 'Loại danh mục, ví dụ loại xe, loại trạm, trạng thái trạm.';
comment on column core.category_group.code is 'Khóa ổn định cho code gọi tới, không đổi khi sửa name.';

create table core.category (
  category_id       uuid primary key default gen_random_uuid(),
  category_group_id uuid not null references core.category_group (category_group_id),
  code              text not null check (code ~ '^[a-z][a-z0-9_]*$'),
  name              text not null check (length(btrim(name)) > 0),
  description       text,
  sort_order        smallint not null default 0,
  is_active         boolean not null default true,
  -- Code chỉ cần duy nhất trong một nhóm: 'swap' vừa là loại xe vừa là loại trạm.
  unique (category_group_id, code)
);
comment on table core.category is 'Mục chi tiết của một category_group, ví dụ nhóm xe có xe máy, xe ô tô, xe đổi pin.';

create index category_group_id_sort_idx on core.category (category_group_id, sort_order);

-- Giá trị khớp với các ràng buộc check đang có trong 0002, để hai nơi không lệch nhau.
insert into core.category_group (code, name, description, sort_order) values
  ('vehicle_type',   'Loại xe',           'Khớp vehicle_model.vehicle_type và charger.vehicle_type.', 1),
  ('station_kind',   'Loại trạm',         'Khớp station.service_type.',                               2),
  ('station_status', 'Trạng thái trạm',   'Khớp station.status.',                                     3);

insert into core.category (category_group_id, code, name, sort_order)
select g.category_group_id, v.code, v.name, v.sort_order
from core.category_group g
join (values
  ('vehicle_type',   'motorbike',   'Xe máy',               1),
  ('vehicle_type',   'car',         'Xe ô tô',              2),
  ('vehicle_type',   'swap',        'Xe đổi pin',           3),
  ('station_kind',   'charging',    'Trạm sạc',             1),
  ('station_kind',   'swap',        'Điểm đổi pin',         2),
  ('station_status', 'operational', 'Hoạt động',            1),
  ('station_status', 'maintenance', 'Bảo trì',              2),
  ('station_status', 'planned',     'Sắp mở',               3),
  ('station_status', 'closed',      'Đã đóng',              4)
) as v(group_code, code, name, sort_order) on v.group_code = g.code;

grant select on core.category_group, core.category to da_ro;
COMMIT;
