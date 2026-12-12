# Runtime image only. The jar is built (and tested) by GitHub Actions first:
#   ./gradlew build  →  build/libs/deepak-caterers-api-*.jar
FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app app
WORKDIR /app
COPY build/libs/deepak-caterers-api-*.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
