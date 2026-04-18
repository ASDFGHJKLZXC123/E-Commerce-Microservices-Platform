# Runtime-only Dockerfile; pre-build JAR with ./mvnw -pl eureka-server -am package -DskipTests
FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r app && useradd -r -g app app
WORKDIR /app
COPY target/*.jar app.jar
RUN chown -R app:app /app
USER app
EXPOSE 8761
HEALTHCHECK --interval=10s --timeout=5s --retries=10 CMD wget --spider -q http://localhost:8761/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
