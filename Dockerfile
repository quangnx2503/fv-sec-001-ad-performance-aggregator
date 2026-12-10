# Build stage: compile, run the tests and build the shaded JAR.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q package

# Runtime stage: JRE only, no build tools or sources.
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/ad-aggregator.jar /app/ad-aggregator.jar
ENTRYPOINT ["java", "-Xms128m", "-Xmx256m", "-jar", "/app/ad-aggregator.jar"]
CMD ["--input", "/data/ad_data.csv", "--output", "/results"]
