# GraalVM-for-JDK-21 multi-stage image (D-10). JVM runtime only — NOT native-image (Phase 1 scope).
# Community JDK 21 image (ghcr) avoids Oracle container-registry pull/auth friction in dev/CI;
# swap to container-registry.oracle.com/graalvm/jdk:21 if your deployment mandates OTN images.
FROM ghcr.io/graalvm/jdk-community:21 AS build
WORKDIR /build
COPY . .
RUN chmod +x mvnw && ./mvnw -B -DskipTests package

# Runtime stage: single deployable jar.
#
# Dual-mode persistence (D-13):
#   Default (no profile): H2 file database at /data via MOCKBOARD_DATA_DIR.
#   PostgreSQL: docker-compose.yml sets SPRING_PROFILES_ACTIVE=postgres and
#   SPRING_DATASOURCE_* pointing at the postgres service; /data volume unused.
# Do NOT bake SPRING_PROFILES_ACTIVE=postgres or production credentials into the image.
FROM ghcr.io/graalvm/jdk-community:21
WORKDIR /app
COPY --from=build /build/target/mock-board-*.jar app.jar
ENV MOCKBOARD_DATA_DIR=/data
VOLUME /data
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
