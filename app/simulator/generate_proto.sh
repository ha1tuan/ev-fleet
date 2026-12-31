#!/usr/bin/env bash
# Sinh mã Python từ app/contracts/telemetry.proto. Chạy lại mỗi khi đổi hợp đồng.
set -euo pipefail
cd "$(dirname "$0")"

# Đường dẫn tuyệt đối: đường dẫn tương đối làm Python kêu sys.prefix không khớp.
PYTHON="${PYTHON:-$(cd .. && pwd)/.venv-linux/bin/python}"
command -v "$PYTHON" >/dev/null 2>&1 || PYTHON=python3

mkdir -p src/proto
touch src/proto/__init__.py

"$PYTHON" -m grpc_tools.protoc \
  -I ../contracts \
  --python_out=src/proto \
  --pyi_out=src/proto \
  --grpc_python_out=src/proto \
  ../contracts/telemetry.proto

# grpc_tools sinh "import telemetry_pb2" kiểu tuyệt đối; đổi sang tương đối để gói proto tự chứa.
sed -i 's/^import telemetry_pb2 as telemetry__pb2$/from . import telemetry_pb2 as telemetry__pb2/' \
  src/proto/telemetry_pb2_grpc.py

echo "Đã sinh mã vào src/proto/"
