# Two stages: Maven builds the executable jar, and a slim Java 21 runtime runs it.

# ---- build stage ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

# Download dependencies first, so this layer is cached until pom.xml changes.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q -DskipTests package

# ---- runtime stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as a non-root user.
RUN groupadd --system courseassist && useradd --system --gid courseassist courseassist
COPY --from=build /build/target/courseassist-ai-0.1.0.jar app.jar
USER courseassist

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
