FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -pl vetcare-service -am package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/vetcare-service/target/*.jar app.jar
RUN useradd --system --no-create-home app
USER app
ENTRYPOINT ["java", "-jar", "app.jar"]