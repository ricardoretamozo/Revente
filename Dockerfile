# Build Stage
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# Run Stage
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 revente && mkdir -p /app/uploads && chown revente /app/uploads
COPY --from=build /app/target/*.jar app.jar
USER revente
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD curl -fs http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
