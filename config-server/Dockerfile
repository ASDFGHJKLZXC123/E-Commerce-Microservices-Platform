FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r app && useradd -r -g app app
WORKDIR /app
COPY target/*.jar app.jar
RUN chown -R app:app /app
USER app
EXPOSE 8888
HEALTHCHECK --interval=10s --timeout=5s --retries=10 CMD wget --spider -q http://localhost:8888/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
