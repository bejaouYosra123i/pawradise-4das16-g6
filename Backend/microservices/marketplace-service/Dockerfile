FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace
COPY . .
RUN mvn -B -pl marketplace-service -am package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/marketplace-service/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]