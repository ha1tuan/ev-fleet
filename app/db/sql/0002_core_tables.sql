-- Tạo 15 bảng core (10 master, 5 sự kiện), index và quyền đọc cho da_ro.
-- Điều kiện: đã có schema core và extension PostGIS (Supabase: schema extensions)
BEGIN;
INSERT INTO schema_migrations (version) VALUES ('0002');

-- LOCAL: chỉ có hiệu lực trong transaction này.
set local search_path = core, public, extensions;

-- ============================ MASTER (10 bảng) ============================
create table core.admin_boundary (
  ward_id            uuid primary key,
  name               text not null,
  admin_level        smallint not null check (admin_level in (4, 6)),
  area_m2            numeric check (area_m2 > 0),
  geom               geometry(MultiPolygon, 4326) not null,
  source_system      text not null,
  external_id        text not null,
  source_batch_id    text,
  collected_at       timestamptz,
  data_origin        text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  assumption_details jsonb not null default '{}'::jsonb,
  unique (source_system, external_id)
);
comment on table core.admin_boundary is 'Ranh giới TP Hà Nội (admin_level 4) và 126 xã/phường (6), từ OSM.';

create table core.vehicle_model (
  model_id               uuid primary key,
  vehicle_type           text not null check (vehicle_type in ('car', 'motorbike')),
  brand                  text not null,
  model_name             text not null,
  version_name           text,
  battery_kwh_usable     numeric not null check (battery_kwh_usable > 0),
  range_km               numeric not null check (range_km > 0),
  consumption_kwh_per_km numeric not null check (consumption_kwh_per_km > 0),
  battery_type           text,
  battery_swap           boolean not null default false,
  max_charge_power_kw    numeric check (max_charge_power_kw > 0),
  price_vnd              bigint check (price_vnd > 0),
  source_system          text not null,
  external_id            text not null,
  source_batch_id        text,
  collected_at           timestamptz,
  data_origin            text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  assumption_details     jsonb not null default '{}'::jsonb,
  unique (source_system, external_id),
  check (vehicle_type = 'motorbike' or battery_type is null),
  check (not battery_swap or battery_type is not null)
);
comment on table core.vehicle_model is 'Mẫu xe (theo phiên bản). battery_type null với ô tô; xe đổi pin phải có battery_type.';

create table core.vehicle (
  vehicle_id    uuid primary key,
  model_id      uuid not null references core.vehicle_model (model_id),
  status        text not null check (status in ('active', 'maintenance', 'retired')),
  source_system text not null default 'generator',
  data_origin   text not null default 'synthetic' check (data_origin = 'synthetic'),
  seed_version  text not null
);
comment on table core.vehicle is 'Xe giả lập; vehicle_id là định danh giả (UUID), không có biển số.';

create table core.station (
  station_id         uuid primary key,
  service_type       text not null check (service_type in ('charging', 'swap')),
  name               text,
  operator           text,
  address            text,
  ward_id            uuid references core.admin_boundary (ward_id),
  geom               geometry(Point, 4326) not null,
  h3_res8            text not null,
  h3_res9            text not null,
  status             text not null check (status in ('operational', 'maintenance', 'planned', 'closed')),
  opening_hours      text,
  access             text,
  source_count       smallint not null default 1 check (source_count >= 1),
  source_system      text not null,
  external_id        text not null,
  source_batch_id    text,
  collected_at       timestamptz,
  data_origin        text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  assumption_details jsonb not null default '{}'::jsonb,
  unique (source_system, external_id)
);
comment on table core.station is 'Trạm sạc / điểm đổi pin sau loại trùng. Provenance là của bản ghi chính; mọi nguồn đã gộp ở staging.station_source_link.';

create table core.charger (
  charger_id         uuid primary key,
  station_id         uuid not null references core.station (station_id),
  charger_no         smallint not null check (charger_no >= 1),
  vehicle_type       text not null check (vehicle_type in ('car', 'motorbike')),
  power_kw           numeric not null check (power_kw > 0),
  power_type         text check (power_type in ('AC', 'DC')),
  connector_type     text,
  port_count         smallint not null check (port_count >= 1),
  status             text not null check (status in ('operational', 'maintenance', 'fault', 'offline')),
  data_origin        text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  assumption_details jsonb not null default '{}'::jsonb,
  seed_version       text,
  unique (station_id, charger_no)
);
comment on table core.charger is 'Trụ sạc. Chỉ thuộc trạm service_type = charging (kiểm bằng test).';

create table core.charger_port (
  port_id        uuid primary key,
  charger_id     uuid not null references core.charger (charger_id),
  port_no        smallint not null check (port_no >= 1),
  connector_type text,
  status         text not null check (status in ('available', 'occupied', 'fault', 'offline')),
  data_origin    text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  unique (charger_id, port_no)
);
comment on table core.charger_port is 'Từng cổng của trụ; app.reservation (BE) giữ chỗ theo port_id. Số dòng mỗi trụ = port_count (test).';

create table core.swap_cabinet (
  cabinet_id         uuid primary key,
  station_id         uuid not null references core.station (station_id),
  cabinet_no         smallint not null check (cabinet_no >= 1),
  slot_count         smallint not null check (slot_count > 0),
  battery_type       text not null,
  status             text not null check (status in ('operational', 'maintenance', 'fault', 'offline')),
  data_origin        text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  assumption_details jsonb not null default '{}'::jsonb,
  seed_version       text,
  unique (station_id, cabinet_no)
);
comment on table core.swap_cabinet is 'Tủ đổi pin. Chỉ thuộc trạm service_type = swap (kiểm bằng test).';

create table core.battery_slot (
  slot_id     uuid primary key,
  cabinet_id  uuid not null references core.swap_cabinet (cabinet_id),
  slot_no     smallint not null check (slot_no >= 1),
  slot_status text not null check (slot_status in ('in_service', 'fault')),
  data_origin text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  unique (cabinet_id, slot_no)
);
comment on table core.battery_slot is 'Khe trong tủ. Khe có pin = có dòng core.battery trỏ tới; khe không lưu battery_id.';

create table core.battery (
  battery_id     uuid primary key,
  battery_type   text not null,
  capacity_kwh   numeric not null check (capacity_kwh > 0),
  status         text not null check (status in ('available', 'charging', 'in_vehicle', 'fault', 'retired')),
  slot_id        uuid unique references core.battery_slot (slot_id),
  vehicle_id     uuid references core.vehicle (vehicle_id),
  soc            real not null check (soc between 0 and 100),
  soc_updated_at timestamptz not null,
  source_system  text not null default 'generator',
  data_origin    text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  seed_version   text,
  constraint battery_one_place         check (num_nonnulls(slot_id, vehicle_id) <= 1),
  constraint battery_in_vehicle_status check ((status = 'in_vehicle') = (vehicle_id is not null)),
  constraint battery_in_slot_status    check (status not in ('available', 'charging') or slot_id is not null),
  constraint battery_retired_nowhere   check (status <> 'retired' or (slot_id is null and vehicle_id is null))
);
comment on table core.battery is 'Từng viên pin. Vị trí pin chỉ ghi ở đây: slot_id (trong tủ) hoặc vehicle_id (trên xe), tối đa một.';

create table core.candidate_site (
  site_id            uuid primary key,
  poi_type           text not null check (poi_type in ('fuel', 'convenience', 'parking')),
  name               text,
  ward_id            uuid references core.admin_boundary (ward_id),
  geom               geometry(Point, 4326) not null,
  h3_res8            text not null,
  h3_res9            text not null,
  area_m2            numeric check (area_m2 >= 0),
  rent_vnd_month     bigint check (rent_vnd_month >= 0),
  install_cost_vnd   bigint check (install_cost_vnd >= 0),
  grid_capacity_kw   numeric check (grid_capacity_kw >= 0),
  source_system      text not null,
  external_id        text not null,
  source_batch_id    text,
  collected_at       timestamptz,
  data_origin        text not null check (data_origin in ('observed', 'assumed', 'synthetic')),
  assumption_details jsonb not null default '{}'::jsonb,
  unique (source_system, external_id)
);
comment on table core.candidate_site is 'Vị trí ứng viên đặt trạm/tủ. Chi phí, diện tích, công suất điện bổ sung ở tuần 5.';

-- ============================ SỰ KIỆN (5 bảng) ============================
create table core.charging_session (
  session_id           uuid primary key default gen_random_uuid(),
  vehicle_id           uuid not null references core.vehicle (vehicle_id),
  station_id           uuid not null references core.station (station_id),
  charger_id           uuid references core.charger (charger_id),
  port_id              uuid references core.charger_port (port_id),
  arrived_at           timestamptz not null,
  started_at           timestamptz,
  ended_at             timestamptz,
  outcome              text not null check (outcome in ('success', 'abandoned', 'failed', 'in_progress')),
  failure_reason       text check (failure_reason in ('station_full', 'charger_fault', 'other')),
  soc_start            real check (soc_start between 0 and 100),
  soc_end              real check (soc_end between 0 and 100),
  energy_delivered_kwh numeric check (energy_delivered_kwh >= 0),
  source_system        text not null default 'simulator',
  simulation_run_id    uuid,
  generated_at         timestamptz not null default now(),
  check (outcome <> 'success' or (charger_id is not null and started_at is not null and ended_at is not null)),
  check (outcome not in ('abandoned', 'failed') or failure_reason is not null),
  check (outcome in ('abandoned', 'failed') or failure_reason is null),
  check (started_at is null or started_at >= arrived_at),
  check (ended_at is null or ended_at >= started_at),
  check (port_id is null or charger_id is not null)
);
comment on table core.charging_session is 'Mọi lượt xe đến trạm sạc, kể cả bỏ đi.';

create table core.swap_session (
  session_id          uuid primary key default gen_random_uuid(),
  vehicle_id          uuid not null references core.vehicle (vehicle_id),
  cabinet_id          uuid not null references core.swap_cabinet (cabinet_id),
  battery_returned_id uuid references core.battery (battery_id),
  battery_received_id uuid references core.battery (battery_id),
  arrived_at          timestamptz not null,
  started_at          timestamptz,
  ended_at            timestamptz,
  soc_returned        real check (soc_returned between 0 and 100),
  soc_received        real check (soc_received between 0 and 100),
  outcome             text not null check (outcome in ('success', 'abandoned', 'failed', 'in_progress')),
  failure_reason      text check (failure_reason in ('no_full_battery', 'cabinet_fault', 'incompatible', 'other')),
  source_system       text not null default 'simulator',
  simulation_run_id   uuid,
  generated_at        timestamptz not null default now(),
  check (outcome <> 'success' or (battery_returned_id is not null and battery_received_id is not null
                                  and battery_returned_id <> battery_received_id
                                  and started_at is not null and ended_at is not null)),
  check (outcome not in ('abandoned', 'failed') or failure_reason is not null),
  check (outcome in ('abandoned', 'failed') or failure_reason is null),
  check (started_at is null or started_at >= arrived_at),
  check (ended_at is null or ended_at >= started_at)
);
comment on table core.swap_session is 'Mọi lượt xe đến tủ đổi pin, kể cả bỏ đi. Pin trả phải khác pin nhận.';

create table core.charger_status_history (
  charger_id      uuid not null references core.charger (charger_id),  -- tổng hợp cả trụ; từng cổng: port_status_history
  ts              timestamptz not null,
  status          text not null check (status in ('operational', 'maintenance', 'fault', 'offline')),
  available_ports smallint not null check (available_ports >= 0),
  primary key (charger_id, ts)
);

create table core.port_status_history (
  port_id uuid not null references core.charger_port (port_id),
  ts      timestamptz not null,
  status  text not null check (status in ('available', 'occupied', 'fault', 'offline')),
  primary key (port_id, ts)
);
comment on table core.port_status_history is 'Lịch sử trạng thái từng cổng sạc. Cùng giá trị status với charger_port.';

create table core.cabinet_status_history (
  cabinet_id         uuid not null references core.swap_cabinet (cabinet_id),
  ts                 timestamptz not null,
  status             text not null check (status in ('operational', 'maintenance', 'fault', 'offline')),
  full_battery_count smallint not null check (full_battery_count >= 0),
  available_slots    smallint not null check (available_slots >= 0),
  primary key (cabinet_id, ts)
);

-- ============================ INDEX ============================
create index station_geom_gix             on core.station using gist (geom);
create index station_h3_res9_idx          on core.station (h3_res9);
create index station_h3_res8_idx          on core.station (h3_res8);
create index station_ward_idx             on core.station (ward_id);
create index candidate_site_geom_gix      on core.candidate_site using gist (geom);
create index candidate_site_h3_res9_idx   on core.candidate_site (h3_res9);
create index candidate_site_h3_res8_idx   on core.candidate_site (h3_res8);
create index admin_boundary_geom_gix      on core.admin_boundary using gist (geom);
create index charger_vehicle_type_idx     on core.charger (vehicle_type, station_id);
create index vehicle_model_idx            on core.vehicle (model_id);
create index battery_vehicle_idx          on core.battery (vehicle_id);
create index charging_session_vehicle_idx on core.charging_session (vehicle_id, arrived_at);
create index charging_session_station_idx on core.charging_session (station_id, arrived_at);
create index swap_session_vehicle_idx     on core.swap_session (vehicle_id, arrived_at);
create index swap_session_cabinet_idx     on core.swap_session (cabinet_id, arrived_at);

-- ============================ QUYỀN ============================
-- be_ro đọc mọi bảng core (quyền mặc định của de_rw). da_ro chỉ đọc 10 bảng master, không đọc 5 bảng sự kiện.
grant select on core.admin_boundary, core.vehicle_model, core.vehicle, core.station, core.charger,
                core.charger_port, core.swap_cabinet, core.battery_slot, core.battery, core.candidate_site
  to da_ro;
COMMIT;
