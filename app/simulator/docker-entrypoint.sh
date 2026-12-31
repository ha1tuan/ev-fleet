#!/bin/bash
# Khởi động simulator trong container.
#
# Mạng đường không nằm trong ảnh (521 MB, dựng từ file .pbf không có trong git), nên lần chạy
# đầu tiên dựng nó vào volume. Những lần sau thấy file rồi thì chạy thẳng.
#
# Mọi tham số truyền cho container được chuyển nguyên vẹn sang src/main.py.
set -euo pipefail

NET_FILE=build/hanoi.net.xml
SOURCE_PBF=/app/hanoi-map/raw/hanoi.osm.pbf

if [[ ! -f "$NET_FILE" ]]; then
    if [[ ! -f "$SOURCE_PBF" ]]; then
        echo "Thiếu $SOURCE_PBF. Gắn file đó vào container, xem app/docker-compose.yml." >&2
        exit 1
    fi
    echo "Chưa có mạng đường, đang dựng. Lần đầu mất vài phút, những lần sau dùng lại ngay." >&2
    python src/build_network.py
fi

exec python src/main.py "$@"
