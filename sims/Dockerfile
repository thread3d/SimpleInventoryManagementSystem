FROM eclipse-temurin:17-jdk AS build

WORKDIR /workspace
COPY . .
RUN chmod +x mvnw && ./mvnw -B -DskipTests package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/target/inventory-management-system-*.jar app.jar

RUN useradd --system --create-home --uid 10001 app \
    && mkdir -p /app/data \
    && chown -R 10001:10001 /app
USER 10001

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
