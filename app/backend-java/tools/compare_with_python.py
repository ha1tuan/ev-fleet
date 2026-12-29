"""Gọi cùng một request tới bản Python và bản Java rồi so kết quả.

Chạy khi cả hai bản đang chạy trên cùng một database:

    python3 app/backend-java/tools/compare_with_python.py
    python3 app/backend-java/tools/compare_with_python.py http://127.0.0.1:8000 http://127.0.0.1:8080

Bỏ qua `request_id` vì mỗi request một mã khác nhau. Khác biệt **cố ý** duy nhất được chấp nhận:
request sai định dạng, bản Python trả 400 còn bản Java trả 422; thân lỗi phải giống hệt nhau.
"""
import json, sys, urllib.error, urllib.request

PY = sys.argv[1] if len(sys.argv) > 1 else "http://127.0.0.1:8000"
JAVA = sys.argv[2] if len(sys.argv) > 2 else "http://127.0.0.1:8080"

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
    "/khong-co-duong-nay",                           # 404
]


def fetch(base, path):
    request = urllib.request.Request(base + path, method="GET")
    try:
        with urllib.request.urlopen(request, timeout=15) as response:
            return response.status, response.read().decode()
    except urllib.error.HTTPError as error:
        return error.code, error.read().decode()


def normalize(raw):
    """Bo request_id vi moi request mot ma khac nhau."""
    try:
        body = json.loads(raw)
    except json.JSONDecodeError:
        return raw
    if isinstance(body, dict) and isinstance(body.get("error"), dict):
        body["error"].pop("request_id", None)
    return json.dumps(body, ensure_ascii=False, sort_keys=True)


same = different = expected = unexpected = 0
for path in CASES:
    py_status, py_raw = fetch(PY, path)
    java_status, java_raw = fetch(JAVA, path)
    py_body, java_body = normalize(py_raw), normalize(java_raw)
    ok_status = py_status == java_status
    ok_body = py_body == java_body
    if ok_status and ok_body:
        same += 1
        print(f"KHỚP      [{py_status}] {path}")
    else:
        different += 1
        label = "CHỈ KHÁC MÃ" if ok_body and (py_status, java_status) == (400, 422) else "LỆCH"
        if label == "CHỈ KHÁC MÃ":
            expected += 1
        else:
            unexpected += 1
        print(f"{label:9} {path}")
        print(f"          Python [{py_status}]: {py_body[:300]}")
        print(f"          Java   [{java_status}]: {java_body[:300]}")

print(f"\nKhớp hoàn toàn: {same}/{len(CASES)}"
      f" · chỉ khác mã 400/422 (cố ý): {expected}"
      f" · lệch thật: {unexpected}")
sys.exit(1 if unexpected else 0)
