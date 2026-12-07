FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN groupadd --system support && useradd --system --gid support support
COPY --from=build --chown=support:support /build/target/volunteer-family-support.jar app.jar
USER support
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
