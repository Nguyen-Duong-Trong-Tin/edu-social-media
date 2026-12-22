# syntax=docker/dockerfile:1
# Runs on amd64 and arm64 (Oracle Ampere). Used by docker/api/docker-compose.yml, see docs/DEPLOY_ORACLE.md
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
# Tests need a database, run them before deploying: sh mvnw test
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
  && mv target/edu-social-media-*.jar app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --no-create-home app
WORKDIR /app
COPY --from=build /build/app.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    TZ=Asia/Ho_Chi_Minh \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=60 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8081
# The port opens only once the application has started
HEALTHCHECK --interval=15s --timeout=3s --start-period=120s --retries=4 \
  CMD ["bash", "-c", "exec 3<>/dev/tcp/127.0.0.1/8081"]
ENTRYPOINT ["java", "-jar", "app.jar"]
