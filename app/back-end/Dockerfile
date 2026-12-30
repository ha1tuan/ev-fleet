# Ảnh Docker của API bản Java. Build từ thư mục gốc của repo:
#   docker build -t evfleet/api-java:dev app/backend-java
# Hoặc để compose lo: (cd app && docker compose --profile api up -d --build)
#
# Hai tầng: tầng build có JDK và Maven Wrapper, tầng chạy chỉ có JRE nên ảnh nhẹ hơn nhiều.
# Test KHÔNG chạy trong lúc build ảnh: test tích hợp cần Docker, mà trong lúc build ảnh thì
# không có Docker. Test chạy ở CI và trên máy bằng ./mvnw -B test.

FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Chép trước phần khai báo phụ thuộc để Docker giữ lại lớp tải thư viện khi chỉ có src/ đổi.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -q -DskipTests package

# Tách jar thành từng lớp: lần build sau chỉ lớp application đổi, lớp thư viện giữ nguyên.
# Đổi tên jar thành backend.jar để ENTRYPOINT không phải nhắc số phiên bản.
RUN mkdir /layers && cd /layers \
    && java -Djarmode=tools -jar /build/target/backend-0.1.0-SNAPSHOT.jar \
        extract --layers --destination . \
    && mv application/*.jar application/backend.jar

FROM eclipse-temurin:21-jre
# curl để HEALTHCHECK gọi được Actuator. Ảnh JRE không có sẵn.
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/*

# Không chạy bằng root.
RUN useradd --system --create-home --uid 10001 evfleet
WORKDIR /app
# Thứ tự từ ít đổi tới hay đổi. Jar trong application/ tự tham chiếu lib/ của dependencies/.
COPY --from=build --chown=evfleet /layers/dependencies/ ./
COPY --from=build --chown=evfleet /layers/snapshot-dependencies/ ./
COPY --from=build --chown=evfleet /layers/application/ ./
USER evfleet

# application.yaml đặt server.address=127.0.0.1 vì trên máy chưa có đăng nhập. Trong container
# thì 127.0.0.1 là chính container nên không ai gọi vào được, phải nghe mọi địa chỉ. Cổng vẫn
# chỉ mở ra 127.0.0.1 của máy, khai trong docker-compose.yml.
ENV SERVER_ADDRESS=0.0.0.0
EXPOSE 8080

# readiness gồm cả kết nối database, nên chỉ xanh khi API thật sự dùng được.
# Đọc SERVER_PORT để lệnh này còn đúng khi chạy ảnh ở cổng khác, ví dụ lúc đối chiếu hai bản.
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS "http://127.0.0.1:${SERVER_PORT:-8080}/actuator/health/readiness" || exit 1

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "backend.jar"]
