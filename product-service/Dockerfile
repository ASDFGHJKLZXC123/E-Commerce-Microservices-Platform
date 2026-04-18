FROM eclipse-temurin:17-jre-jammy
RUN groupadd -r app && useradd -r -g app app
WORKDIR /app
COPY target/*.jar app.jar
RUN chown -R app:app /app
USER app
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
