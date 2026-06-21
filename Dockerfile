# GraalVM-for-JDK-21 multi-stage image (D-10). JVM runtime only — NOT native-image (Phase 1 scope).
# Community JDK 21 image (ghcr) avoids Oracle container-registry pull/auth friction in dev/CI;
# swap to container-registry.oracle.com/graalvm/jdk:21 if your deployment mandates OTN images.
FROM ghcr.io/graalvm/jdk-community:21 AS build
WORKDIR /build
COPY . .
RUN chmod +x mvnw && ./mvnw -B -DskipTests package

# Runtime stage: single deployable jar + H2 file persistence volume (DATA-01/D-09).
FROM ghcr.io/graalvm/jdk-community:21
WORKDIR /app
COPY --from=build /build/target/mock-board-*.jar app.jar
ENV MOCKBOARD_DATA_DIR=/data
VOLUME /data
EXPOSE 8080 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
