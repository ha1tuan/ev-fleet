#!/bin/bash
# Chuẩn bị database rồi áp lần lượt các file trong db/sql/. Docker chỉ chạy khi volume còn trống.
set -e
run() { psql -v ON_ERROR_STOP=1 -q -U "$POSTGRES_USER" -d "$POSTGRES_DB" "$@"; }

run <<'SQL'
CREATE SCHEMA core;
CREATE EXTENSION postgis;
CREATE ROLE da_ro NOLOGIN;
GRANT USAGE ON SCHEMA core TO da_ro;
SQL

for file in /sql/*.sql; do
    echo "áp $file"
    run -f "$file"
done
