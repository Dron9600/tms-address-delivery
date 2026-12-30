FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src src
# Тесты требуют Docker и запускаются отдельно: mvn verify
RUN mvn -B -q package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system tms
COPY --from=build /app/target/tms.jar tms.jar
USER tms
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "tms.jar"]
