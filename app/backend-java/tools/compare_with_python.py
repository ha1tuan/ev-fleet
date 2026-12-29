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
