"""Gọi cùng một request tới bản Python và bản Java rồi so kết quả.

Chạy khi cả hai bản đang chạy trên cùng một database:

    python3 app/backend-java/tools/compare_with_python.py
    python3 app/backend-java/tools/compare_with_python.py http://127.0.0.1:8000 http://127.0.0.1:8080

Bỏ qua `request_id` vì mỗi request một mã khác nhau. Khác biệt **cố ý** duy nhất được chấp nhận:
request sai định dạng, bản Python trả 400 còn bản Java trả 422; thân lỗi phải giống hệt nhau.

Ô vector trả về nhị phân nên so từng byte. `Cache-Control` của ô vector đếm ngược tới mốc 10 phút
nên hai lần gọi có thể lệch vài giây; chỉ so phần đầu `private, max-age=`.

Mỗi ca là một chuỗi đường dẫn (GET), hoặc bộ `(phương thức, đường dẫn, thân)`.

**Ca ghi chỉ được phép là ca bị từ chối trước khi chạm database** — sai định dạng, 404, sai phương
thức. Database đang chạy là database thật của máy, có hơn tám nghìn trạm; không bao giờ đối chiếu
đường thành công của POST, PUT hay DELETE ở đây. Đường thành công đã có
`StationWriteDatabaseTest` khẳng định trên bản sao dựng bằng Testcontainers.
"""
import json, sys, urllib.error, urllib.request

PY = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8000"
JAVA = sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:8080"

MISSING = "00000000-0000-0000-0000-000000000000"

BASE = {
    "name": "Tram doi chieu",
    "status": "operational",
    "address": None,
    "operator": None,
    "opening_hours": None,
    "lat": 21.03,
    "lng": 105.84,
}
CHARGING = BASE | {"kind": "charging", "vehicle_type": "car", "power_kw": 60, "port_count": 2}
SWAP = BASE | {"kind": "swap", "slot_count": 4, "battery_type": "P1"}
SCENARIO = {
    "code": "kb_doi_chieu",
    "name": "Kich ban doi chieu",
    "description": None,
    "context_code": "normal_day",
    "trip_count": 100,
    "is_active": False,
    "vehicle_counts": [],
    "ward_ids": [],
}
EVENT = {
    "scenario_id": MISSING,
    "event_type_code": "demand_surge",
    "name": None,
    "starts_at": "17:00",
    "ends_at": "19:00",
    "station_id": None,
    "magnitude": 2,
    "params": {},
    "ward_ids": [],
    "is_active": True,
}
UPDATE = {
    "name": "Tram doi chieu",
    "status": "operational",
    "address": None,
    "operator": None,
    "opening_hours": None,
    "lat": 21.03,
    "lng": 105.84,
}

CASES = [
    "/api/v1/wards",
    "/api/v1/wards?page=2&page_size=5",
    "/api/v1/wards?sort_dir=desc",
    "/api/v1/wards?sort_by=name&sort_dir=asc&page=1&page_size=3",
    "/api/v1/wards?search=%C4%91%C3%ACnh",          # search=đình
    "/api/v1/wards?search=%20%20",                   # search chi co khoang trang
    "/api/v1/wards?search=khongcophuongnao",
    "/api/v1/wards?search=%25",                      # search=%
    "/api/v1/wards?page_size=100",
    "/api/v1/wards?page=1000000",
    "/api/v1/wards?page_size=101",                   # sai
    "/api/v1/wards?page_size=0",                     # sai
    "/api/v1/wards?page=0",                          # sai
    "/api/v1/wards?page=abc",                        # sai
    "/api/v1/wards?sort_by=password",                # sai
    "/api/v1/wards?sort_dir=up",                     # sai
    "/api/v1/wards?unknown=1",                       # sai
    "/api/v1/wards?unknown=1&page=0",                # sai hai cho
    "/api/v1/wards?page=0&page_size=0&sort_dir=up",  # sai ba cho
    "/api/v1/wards/",                                # dau gach cuoi
    "/api/v1/wards?search=" + "a" * 101,             # sai
    "/api/v1/wards?sort_by=zzz&sort_dir=zzz",        # sai ca hai, kiem thu tu sort_dir truoc
    "/api/v1/categories",
    "/api/v1/categories?page=2&page_size=3",
    "/api/v1/categories?sort_by=name&sort_dir=desc",
    "/api/v1/categories?sort_by=code",
    "/api/v1/categories?group=vehicle_type",
    "/api/v1/categories?group=station_status&sort_by=sort_order",
    "/api/v1/categories?group=khong_co_nhom_nay",
    "/api/v1/categories?group=",                     # chuoi rong, khong phai bo loc
    "/api/v1/categories?search=xe",
    "/api/v1/categories?search=%C3%B4%20t%C3%B4",    # search=ô tô
    "/api/v1/categories?search=%25",                 # search=%
    "/api/v1/categories?group=vehicle_type&search=xe&sort_by=code&sort_dir=desc&page_size=2",
    "/api/v1/categories?page_size=101",              # sai
    "/api/v1/categories?page=0",                     # sai
    "/api/v1/categories?sort_by=group_code",         # sai
    "/api/v1/categories?sort_dir=up",                # sai
    "/api/v1/categories?group=" + "a" * 51,          # sai
    "/api/v1/categories?sort_by=zzz&sort_dir=zzz",   # sai ca hai, kiem thu tu
    "/api/v1/categories?unknown=1&page=0",           # sai hai cho
    "/api/v1/categories/",                           # dau gach cuoi
    # Tram: danh sach
    "/api/v1/stations?page_size=5",
    "/api/v1/stations?page=3&page_size=5",
    "/api/v1/stations?sort_dir=desc&page_size=5",
    "/api/v1/stations?sort_by=free&page_size=5",
    "/api/v1/stations?sort_by=free&sort_dir=desc&page_size=5",
    "/api/v1/stations?kind=swap&page_size=5",
    "/api/v1/stations?kind=charging&vehicle_type=motorbike&page_size=5",
    "/api/v1/stations?has_free=true&page_size=5",
    "/api/v1/stations?has_free=no&page_size=5",
    "/api/v1/stations?categories=swap&page_size=5",
    "/api/v1/stations?categories=charging_car&categories=charging_motorbike&page_size=5",
    "/api/v1/stations?search=M%E1%BB%B9%20%C4%90%C3%ACnh&page_size=5",   # search=Mỹ Đình
    "/api/v1/stations?search=%25&page_size=5",                            # search=%
    "/api/v1/stations?near_lat=21.0278&near_lng=105.8342&sort_by=distance&page_size=5",
    "/api/v1/stations?near_lat=21.0278&near_lng=105.8342&sort_by=distance&sort_dir=desc&page_size=5",
    "/api/v1/stations?page_size=101",                # sai
    "/api/v1/stations?kind=bus",                     # sai
    "/api/v1/stations?kind=",                        # sai
    "/api/v1/stations?vehicle_type=truck",           # sai
    "/api/v1/stations?has_free=maybe",               # sai
    "/api/v1/stations?has_free=2",                   # sai
    "/api/v1/stations?near_lat=91&near_lng=1",       # sai
    "/api/v1/stations?near_lng=181&near_lat=1",      # sai
    "/api/v1/stations?near_lat=abc&near_lng=1",      # sai
    "/api/v1/stations?categories=bad",               # sai, ten truong co chi so
    "/api/v1/stations?categories=bad&categories=worse",
    "/api/v1/stations?categories=swap&categories=bad",
    "/api/v1/stations?near_lat=21",                  # sai luat lien truong, khong neu ten truong
    "/api/v1/stations?near_lng=105",                 # sai luat lien truong
    "/api/v1/stations?sort_by=distance",             # sai luat lien truong
    "/api/v1/stations?near_lat=91",                  # sai truong, luat lien truong khong chay
    "/api/v1/stations?unknown=1&page=0",             # sai hai cho
    "/api/v1/stations/",                             # dau gach cuoi
    # Tram: chi tiet
    "/api/v1/stations/00000000-0000-0000-0000-000000000000",   # 404
    "/api/v1/stations/khong-phai-uuid",                        # sai
    # Tram: o vector
    "/api/v1/stations/tiles/12/3252/1803",
    "/api/v1/stations/tiles/15/26017/14425",
    "/api/v1/stations/tiles/12/3252/1803?categories=swap",
    "/api/v1/stations/tiles/12/3252/1803?categories=charging_car",
    "/api/v1/stations/tiles/12/1/1",                 # o rong
    "/api/v1/stations/tiles/20/1/1",                 # 400 TILE_OUT_OF_RANGE
    "/api/v1/stations/tiles/8/1/1",                  # 400
    "/api/v1/stations/tiles/12/99999/1",             # 400
    "/api/v1/stations/tiles/12/-1/1",                # 400
    "/api/v1/stations/tiles/abc/1/1",                # sai
    "/api/v1/stations/tiles/12/1/1?categories=bad",  # sai
    "/api/v1/stations/tiles/12/1/1?unknown=1",       # sai
    "/api/v1/stations/tiles",                        # khop /{id}, nen bao sai truong id
    "/api/v1/stations/tiles/12",                     # 404
    "/api/v1/stations/tiles/12/1",                   # 404
    "/khong-co-duong-nay",                           # 404
    # Tram: ghi. Chi ca bi tu choi truoc khi cham database — xem ghi chu dau file.
    ("POST", "/api/v1/stations", {}),
    ("POST", "/api/v1/stations", {"zzz": 1, "name": "", "kind": "charging"}),
    ("POST", "/api/v1/stations", CHARGING | {"name": ""}),
    ("POST", "/api/v1/stations", CHARGING | {"name": "a" * 201}),
    ("POST", "/api/v1/stations", CHARGING | {"address": "a" * 301}),
    ("POST", "/api/v1/stations", CHARGING | {"kind": "bus"}),
    ("POST", "/api/v1/stations", CHARGING | {"status": "zzz"}),
    ("POST", "/api/v1/stations", CHARGING | {"lat": 91}),
    ("POST", "/api/v1/stations", CHARGING | {"lng": 181}),
    ("POST", "/api/v1/stations", CHARGING | {"lat": "abc"}),
    ("POST", "/api/v1/stations", CHARGING | {"power_kw": 0}),
    ("POST", "/api/v1/stations", CHARGING | {"power_kw": 1001}),
    ("POST", "/api/v1/stations", CHARGING | {"port_count": 0}),
    ("POST", "/api/v1/stations", CHARGING | {"port_count": 101}),
    ("POST", "/api/v1/stations", SWAP | {"slot_count": 0}),
    ("POST", "/api/v1/stations", SWAP | {"slot_count": 101}),
    ("POST", "/api/v1/stations", SWAP | {"battery_type": ""}),
    ("POST", "/api/v1/stations", SWAP | {"battery_type": "a" * 51}),
    # Sai thiet bi: loi nghiep vu, 400 STATION_EQUIPMENT_INVALID o ca hai ban
    ("POST", "/api/v1/stations", BASE | {"kind": "charging"}),
    ("POST", "/api/v1/stations", BASE | {"kind": "swap"}),
    ("POST", "/api/v1/stations", CHARGING | {"slot_count": 5}),
    ("POST", "/api/v1/stations", SWAP | {"power_kw": 60}),
    ("POST", "/api/v1/stations", "{khong phai json}"),
    ("POST", "/api/v1/stations", "[]"),
    ("POST", "/api/v1/stations/", CHARGING),            # dau gach cuoi
    ("PUT", "/api/v1/stations/" + MISSING, UPDATE),     # 404
    ("PUT", "/api/v1/stations/khong-phai-uuid", UPDATE),
    ("PUT", "/api/v1/stations/" + MISSING, {}),
    ("PUT", "/api/v1/stations/" + MISSING, UPDATE | {"kind": "charging"}),  # truong la
    ("PUT", "/api/v1/stations/" + MISSING, UPDATE | {"lat": 91}),
    ("PUT", "/api/v1/stations/" + MISSING + "/status", {"status": "zzz"}),
    ("PUT", "/api/v1/stations/" + MISSING + "/status", {}),
    ("PUT", "/api/v1/stations/" + MISSING + "/status", {"status": "closed"}),  # 404
    ("PUT", "/api/v1/stations/" + MISSING + "/status", {"status": "closed", "zzz": 1}),
    ("DELETE", "/api/v1/stations/" + MISSING, None),                   # thieu deleted_by
    ("DELETE", "/api/v1/stations/" + MISSING + "?deleted_by=", None),  # rong
    ("DELETE", "/api/v1/stations/" + MISSING + "?deleted_by=toi", None),  # 404
    ("DELETE", "/api/v1/stations/khong-phai-uuid?deleted_by=toi", None),
    ("DELETE", "/api/v1/stations/" + MISSING + "?deleted_by=toi&zzz=1", None),
    ("PATCH", "/api/v1/stations/" + MISSING, UPDATE),   # 405, kem header Allow
    ("POST", "/api/v1/wards", {}),                      # 405
    # Kich ban: doc
    "/api/v1/scenarios",
    "/api/v1/scenarios?page=1&page_size=5",
    "/api/v1/scenarios?sort_by=name&sort_dir=asc",
    "/api/v1/scenarios?sort_by=trip_count&sort_dir=desc",
    "/api/v1/scenarios?context_code=normal_day",
    "/api/v1/scenarios?context_code=",                   # chuoi rong, khong phai bo loc
    "/api/v1/scenarios?is_active=true",
    "/api/v1/scenarios?is_active=no",
    "/api/v1/scenarios?search=kb",
    "/api/v1/scenarios?search=%25",                      # search=%
    "/api/v1/scenarios?page_size=101",                   # sai
    "/api/v1/scenarios?page=0",                          # sai
    "/api/v1/scenarios?sort_by=code",                    # sai
    "/api/v1/scenarios?sort_by=zzz&sort_dir=zzz",        # sai ca hai, kiem thu tu
    "/api/v1/scenarios?page=0&sort_by=zzz&sort_dir=zzz", # ba cho sai
    "/api/v1/scenarios?is_active=2",                     # sai
    "/api/v1/scenarios?context_code=" + "a" * 51,        # sai
    "/api/v1/scenarios?unknown=1&page=0",                # sai hai cho
    "/api/v1/scenarios/",                                # dau gach cuoi
    "/api/v1/scenarios/" + MISSING,                      # 404
    "/api/v1/scenarios/khong-phai-uuid",                 # sai
    # Su kien
    "/api/v1/scenario-events?scenario_id=" + MISSING,
    "/api/v1/scenario-events",                           # thieu scenario_id, sai
    "/api/v1/scenario-events?scenario_id=abc",           # sai
    "/api/v1/scenario-events?scenario_id=abc&sort_by=zzz&sort_dir=zzz",  # thu tu: sort_dir, scenario_id, sort_by
    "/api/v1/scenario-events?scenario_id=" + MISSING + "&sort_by=event_type_code&sort_dir=desc",
    "/api/v1/scenario-events?scenario_id=" + MISSING + "&sort_by=name",  # sai
    "/api/v1/scenario-events?scenario_id=" + MISSING + "&unknown=1",     # sai
    "/api/v1/scenario-events/",                          # dau gach cuoi
    "/api/v1/scenario-events/" + MISSING,                # 404
    "/api/v1/scenario-events/khong-phai-uuid",           # sai
    # Kich ban: ghi. Chi ca bi tu choi truoc khi cham database.
    ("POST", "/api/v1/scenarios", {}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"zzz": 1, "name": ""}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"code": "KB-A"}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"code": ""}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"code": "1kb"}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"name": "a" * 201}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"description": "a" * 1001}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"trip_count": -1}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"trip_count": 10_000_001}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"is_active": "co"}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"context_code": ""}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"vehicle_counts": [{"vehicle_type_code": "", "vehicle_count": -1}]}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"vehicle_counts": [{"vehicle_type_code": "car", "vehicle_count": 1, "zzz": 1}]}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"vehicle_counts": [
        {"vehicle_type_code": "car", "vehicle_count": 1},
        {"vehicle_type_code": "car", "vehicle_count": 2}]}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"vehicle_counts": [
        {"vehicle_type_code": f"v{index}", "vehicle_count": 1} for index in range(21)]}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"ward_ids": ["khong-phai-uuid"]}),
    ("POST", "/api/v1/scenarios", SCENARIO | {"ward_ids": [MISSING] * 201}),
    # Boi canh la: loi nghiep vu 400 SCENARIO_CONTEXT_INVALID, transaction rollback nen khong ghi gi
    ("POST", "/api/v1/scenarios", SCENARIO | {"context_code": "khong_co_boi_canh_nay"}),
    ("POST", "/api/v1/scenarios", "{khong phai json}"),
    ("POST", "/api/v1/scenarios", "[]"),
    ("POST", "/api/v1/scenarios/", SCENARIO),            # dau gach cuoi
    ("PUT", "/api/v1/scenarios/" + MISSING, SCENARIO),   # 404
    ("PUT", "/api/v1/scenarios/khong-phai-uuid", SCENARIO),
    ("PUT", "/api/v1/scenarios/" + MISSING, {}),
    ("PUT", "/api/v1/scenarios/" + MISSING, SCENARIO | {"zzz": 1}),
    ("PUT", "/api/v1/scenarios/" + MISSING + "/active", {"is_active": True}),   # 404
    ("PUT", "/api/v1/scenarios/" + MISSING + "/active", {}),
    ("PUT", "/api/v1/scenarios/" + MISSING + "/active", {"is_active": True, "zzz": 1}),
    ("PUT", "/api/v1/scenarios/" + MISSING + "/active", {"is_active": "co"}),
    ("DELETE", "/api/v1/scenarios/" + MISSING, None),    # 404
    ("DELETE", "/api/v1/scenarios/khong-phai-uuid", None),
    # Su kien: ghi
    ("POST", "/api/v1/scenario-events", {}),
    ("POST", "/api/v1/scenario-events", EVENT | {"zzz": 1, "event_type_code": ""}),
    ("POST", "/api/v1/scenario-events", EVENT | {"scenario_id": "khong-phai-uuid"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"name": "a" * 201}),
    ("POST", "/api/v1/scenario-events", EVENT | {"starts_at": "25:00"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"starts_at": "17"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"starts_at": "17:00+07:00"}),  # khong neu ten truong
    ("POST", "/api/v1/scenario-events", EVENT | {"starts_at": "17:00:30"}),     # hop le, 500 vi kich ban khong co
    ("POST", "/api/v1/scenario-events", EVENT | {"magnitude": 0}),
    ("POST", "/api/v1/scenario-events", EVENT | {"magnitude": 1001}),
    ("POST", "/api/v1/scenario-events", EVENT | {"station_id": "khong-phai-uuid"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"params": []}),
    ("POST", "/api/v1/scenario-events", EVENT | {"params": {f"k{index}": 1 for index in range(21)}}),
    ("POST", "/api/v1/scenario-events", EVENT | {"params": {"a": {"b": {"c": {"d": {"e": {"f": 1}}}}}}}),
    ("POST", "/api/v1/scenario-events", EVENT | {"params": {"a": "x" * 4096}}),
    ("POST", "/api/v1/scenario-events", EVENT | {"ward_ids": ["khong-phai-uuid"]}),
    ("POST", "/api/v1/scenario-events", EVENT | {"ward_ids": [MISSING] * 201}),
    # Luat nghiep vu: 400 kem ma rieng
    ("POST", "/api/v1/scenario-events", EVENT | {"starts_at": "19:00", "ends_at": "17:00"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"starts_at": "17:00", "ends_at": "17:00"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"magnitude": None}),
    ("POST", "/api/v1/scenario-events", EVENT | {"event_type_code": "station_down"}),
    ("POST", "/api/v1/scenario-events", EVENT | {"event_type_code": "station_down", "magnitude": None}),
    ("POST", "/api/v1/scenario-events", "[]"),
    ("PUT", "/api/v1/scenario-events/" + MISSING, {}),
    ("PUT", "/api/v1/scenario-events/khong-phai-uuid", EVENT),
    ("PUT", "/api/v1/scenario-events/" + MISSING, EVENT | {"starts_at": "19:00", "ends_at": "17:00"}),
    ("DELETE", "/api/v1/scenario-events/" + MISSING, None),   # 404
    ("DELETE", "/api/v1/scenario-events/khong-phai-uuid", None),

    # GET /routes. Doc tu GraphHopper nen duong thanh cong cung doi chieu duoc: khong cham database.
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430",
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&vehicle=car",
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&vehicle=motorbike",
    "/api/v1/routes?start=21.0045,105.8430&end=21.02631,105.85852",
    "/api/v1/routes/?start=21.02631,105.85852&end=21.0045,105.8430",   # 307
    "/api/v1/routes?start=%2021.02631%20,%20105.85852%20&end=21.0045,105.8430",
    # Gui hai lan cung mot ten: Starlette giu gia tri cuoi.
    "/api/v1/routes?start=21.0,105.0&start=21.02631,105.85852&end=21.0045,105.8430",
    "/api/v1/routes",                                                  # thieu ca hai
    "/api/v1/routes?start=21.02631,105.85852",                         # thieu end
    "/api/v1/routes?end=21.0045,105.8430",                             # thieu start
    "/api/v1/routes?start=abc&end=21.0045,105.8430",
    "/api/v1/routes?start=&end=21.0045,105.8430",
    "/api/v1/routes?start=21.0&end=21.0045,105.8430",
    "/api/v1/routes?start=21.0,105.8,0&end=21.0045,105.8430",
    "/api/v1/routes?start=21.0,&end=21.0045,105.8430",
    "/api/v1/routes?start=21.0d,105.8&end=21.0045,105.8430",
    "/api/v1/routes?start=0x1p3,105.8&end=21.0045,105.8430",
    "/api/v1/routes?start=2_1.0,105.8&end=21.0045,105.8430",           # Python nhan gach duoi
    "/api/v1/routes?start=91,105.8&end=21.0045,105.8430",              # start.lat
    "/api/v1/routes?start=-91,105.8&end=21.0045,105.8430",
    "/api/v1/routes?start=nan,105.8&end=21.0045,105.8430",
    "/api/v1/routes?start=inf,105.8&end=21.0045,105.8430",
    "/api/v1/routes?start=21.0,181&end=21.0045,105.8430",              # start.lng
    "/api/v1/routes?start=21.02631,105.85852&end=91,105.8",            # end.lat
    "/api/v1/routes?start=abc&end=def",                                # start, end
    "/api/v1/routes?start=abc&end=91,105.8",                           # start, end.lat
    "/api/v1/routes?start=21.000000000000000000000000000000000000000000000001,105.8&end=21.0045,105.8430",
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&vehicle=truck",
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&vehicle=",
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&vehicle=CAR",
    "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430&unknown=1",
    "/api/v1/routes?start=abc&end=21.0045,105.8430&unknown=1",         # start, unknown
    "/api/v1/routes?start=21.02631,105.85852&end=21.02631,105.85852",  # trung nhau, khong neu truong
    "/api/v1/routes?start=abc&end=abc",                                # sai dang truoc luat lien truong
    # Diem ngoai vung ban do Ha Noi: GraphHopper phan, nen la 400 nghiep vu chu khong phai 422.
    "/api/v1/routes?start=10.77,106.70&end=21.0045,105.8430",
    "/api/v1/routes?start=21.02631,105.85852&end=21.5,106.3",
    ("POST", "/api/v1/routes?start=21.02631,105.85852&end=21.0045,105.8430", None),   # 405

    # Tham so lap lai o cac danh sach: Spring noi bang dau phay, Starlette giu gia tri cuoi.
    "/api/v1/wards?page=2&page=1",
    "/api/v1/stations?page_size=5&page_size=3",
    "/api/v1/scenarios?sort_dir=asc&sort_dir=desc",
]


TILE_TYPE = "application/vnd.mapbox-vector-tile"


def fetch(base, method, path, body):
    data = None
    headers = {}
    if body is not None:
        # Chuoi la than JSON hong co y; dict thi tu ma hoa.
        data = body.encode() if isinstance(body, str) else json.dumps(body).encode()
        headers["Content-Type"] = "application/json"
    request = urllib.request.Request(base + path, method=method, data=data, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            return response.status, response.read(), response.headers
    except urllib.error.HTTPError as error:
        return error.code, error.read(), error.headers


def normalize(raw, headers):
    """Bo request_id vi moi request mot ma khac nhau. Than nhi phan thi giu nguyen byte."""
    kind = headers.get("Content-Type", "")
    if kind.startswith(TILE_TYPE):
        # So tung byte, va kem theo phan dau cua Cache-Control de biet header co dat khong.
        prefix = headers.get("Cache-Control", "").split("=")[0]
        return f"{TILE_TYPE} {prefix} {raw.hex()}"
    text = raw.decode()
    try:
        body = json.loads(text)
    except json.JSONDecodeError:
        return text
    if isinstance(body, dict) and isinstance(body.get("error"), dict):
        body["error"].pop("request_id", None)
    return json.dumps(body, ensure_ascii=False, sort_keys=True)


same = different = expected = unexpected = 0
for case in CASES:
    method, path, body = ("GET", case, None) if isinstance(case, str) else case
    label_path = path if method == "GET" else f"{method} {path}"
    py_status, py_raw, py_headers = fetch(PY, method, path, body)
    java_status, java_raw, java_headers = fetch(JAVA, method, path, body)
    py_body = normalize(py_raw, py_headers)
    java_body = normalize(java_raw, java_headers)
    ok_status = py_status == java_status
    ok_body = py_body == java_body
    if ok_status and ok_body:
        same += 1
        print(f"KHỚP      [{py_status}] {label_path}")
    else:
        different += 1
        label = "CHỈ KHÁC MÃ" if ok_body and (py_status, java_status) == (400, 422) else "LỆCH"
        if label == "CHỈ KHÁC MÃ":
            expected += 1
        else:
            unexpected += 1
        print(f"{label:9} {label_path}")
        print(f"          Python [{py_status}]: {py_body[:300]}")
        print(f"          Java   [{java_status}]: {java_body[:300]}")

print(f"\nKhớp hoàn toàn: {same}/{len(CASES)}"
      f" · chỉ khác mã 400/422 (cố ý): {expected}"
      f" · lệch thật: {unexpected}")
sys.exit(1 if unexpected else 0)
