# Multi-stage build for SpecTest Web (Java 21)
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY source/pom.xml ./pom.xml
COPY source/.mvn ./.mvn
COPY source/mvnw ./mvnw
RUN chmod +x ./mvnw && ./mvnw -B dependency:go-offline
COPY source/src ./src
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN groupadd --system spectest && useradd --system --gid spectest --create-home spectest
WORKDIR /app
COPY --from=build /build/target/spectest-web-*.jar /app/spectest-web.jar
RUN mkdir -p /app/data/workspaces && chown -R spectest:spectest /app
USER spectest
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/spectest-web.jar"]
