# Ảnh Docker của simulator. Build và chạy bằng compose, từ thư mục app:
#   docker compose --profile simulator up -d --build
#
# Nền là ubuntu:resolute vì kho `universe` của bản này có đúng SUMO 1.25.0 như trên máy.
# ĐỪNG đổi sang `ubuntu:25.10`: nhãn đó hiện trỏ vào ảnh có kho apt của `questing`, chỉ có
# SUMO 1.18 — bản đó thiếu traci.vehicletype.setMass nên simulator chết ngay lúc khởi động.
# Đổi nền thì phải kiểm lại: docker run --rm <ảnh> sumo --version.
#
# Build context là thư mục app/, không phải app/simulator/, vì ảnh cần cả contracts/telemetry.proto.
#
# Mạng đường KHÔNG nướng vào ảnh: nó nặng 521 MB và dựng từ hanoi.osm.pbf vốn không nằm trong
# git. Lần chạy đầu container tự dựng vào volume, xem docker-entrypoint.sh.

FROM ubuntu:resolute AS build

ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update \
    && apt-get install -y --no-install-recommends python3 python3-venv \
    && rm -rf /var/lib/apt/lists/*

# venv riêng để không đụng python của hệ thống: Ubuntu chặn pip cài thẳng vào system.
RUN python3 -m venv /venv
ENV PATH="/venv/bin:$PATH"

WORKDIR /build
# Chép trước phần khai báo thư viện để Docker giữ lại lớp cài đặt khi chỉ có src/ đổi.
COPY simulator/requirements.txt ./
RUN pip install --no-cache-dir -U pip \
    && pip install --no-cache-dir -r requirements.txt \
    && pip install --no-cache-dir grpcio-tools==1.86.1

# Sinh code gRPC từ hợp đồng. generate_proto.sh tìm .proto ở ../contracts/ so với thư mục
# simulator, nên ở đây dựng lại đúng cấu trúc đó.
WORKDIR /build/simulator
COPY simulator/generate_proto.sh ./
COPY simulator/src/ src/
COPY contracts/telemetry.proto /build/contracts/telemetry.proto
RUN PYTHON=python bash generate_proto.sh

FROM ubuntu:resolute

ENV DEBIAN_FRONTEND=noninteractive
# sumo: bộ mô phỏng. sumo-tools: thư viện traci ở /usr/share/sumo/tools.
# Không cài sumo-gui: trong container không có màn hình, chạy ngầm là đủ.
RUN apt-get update \
    && apt-get install -y --no-install-recommends python3 sumo sumo-tools \
    && rm -rf /var/lib/apt/lists/*
ENV SUMO_HOME=/usr/share/sumo

# Không chạy bằng root. uid cố định để volume giữ đúng chủ sở hữu giữa các lần build.
RUN useradd --system --create-home --uid 10002 evfleet

ENV PATH="/venv/bin:$PATH" PYTHONPATH=/app/simulator/src PYTHONUNBUFFERED=1
COPY --from=build /venv /venv

WORKDIR /app/simulator
COPY --chown=evfleet simulator/src/ src/
COPY --from=build --chown=evfleet /build/simulator/src/proto/ src/proto/
COPY --chown=evfleet simulator/config.yaml simulator/vehicle_types.yaml ./
COPY simulator/docker-entrypoint.sh /usr/local/bin/docker-entrypoint.sh

# Thư mục build phải có sẵn và thuộc về evfleet: volume rỗng gắn vào sẽ thừa hưởng quyền này.
RUN mkdir -p build && chown evfleet build && chmod +x /usr/local/bin/docker-entrypoint.sh

USER evfleet
# Không đặt HEALTHCHECK: simulator không mở cổng nào, chỉ phát dữ liệu đi. Tiến trình chết thì
# Docker tự thấy; còn "chạy đúng hay không" phải nhìn dòng tóm tắt trong log.
ENTRYPOINT ["docker-entrypoint.sh"]
CMD ["--sink=grpc"]
