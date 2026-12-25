#!/usr/bin/env bash
# Chuẩn bị database EV Fleet trên PostgreSQL cài sẵn trên máy, rồi áp lần lượt db/sql/.
# PostgreSQL này phải có PostGIS, nếu không thì CREATE EXTENSION postgis sẽ lỗi.
#
# Chạy từ thư mục gốc của repo, một lần cho mỗi database mới:
#
#   set -a; source app/.env; set +a
#   psql "${DATABASE_URL%/*}/postgres" -c "CREATE DATABASE \"ev-fleet-db\" TEMPLATE template0 \
#       ENCODING UTF8 LOCALE_PROVIDER icu ICU_LOCALE 'vi'"
#   bash app/db/init-local.sh
#
# Locale tiếng Việt là bắt buộc: locale C làm ILIKE không khớp chữ hoa có dấu (TRẠM với trạm).
set -euo pipefail

: "${DATABASE_URL:?chưa đặt, chạy: set -a; source app/.env; set +a}"
cd "$(dirname "$0")"

run() { psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -q "$@"; }

# Chạy lại lần hai: các file trong sql/ tự báo trùng khóa ở schema_migrations và không đổi gì,
# nên phần dưới đây cũng phải chịu được chạy lại.
run <<'SQL'
CREATE SCHEMA IF NOT EXISTS core;
CREATE EXTENSION IF NOT EXISTS postgis;
DO $$ BEGIN
    CREATE ROLE da_ro NOLOGIN;
EXCEPTION WHEN duplicate_object THEN NULL;
END $$;
GRANT USAGE ON SCHEMA core TO da_ro;
SQL

for file in sql/*.sql; do
    echo "áp $file"
    run -f "$file"
done

echo "xong. Dữ liệu ban đầu: for f in app/db/seed/*.sql; do psql \"\$DATABASE_URL\" -v ON_ERROR_STOP=1 -f \"\$f\"; done"
