# ---------- Этап 1: сборка ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
# Сначала только pom.xml — зависимости кешируются отдельным слоем
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package -DskipTests

# ---------- Этап 2: запуск ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app \
    && mkdir -p /app/uploads /app/logs && chown -R app:app /app
COPY --from=build /build/target/tax-system.jar app.jar
USER app

ENV UPLOAD_DIR=/app/uploads \
    LOG_DIR=/app/logs \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -Dfile.encoding=UTF-8"

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
