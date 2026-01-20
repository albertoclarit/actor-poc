FROM eclipse-temurin:17-jdk AS build

WORKDIR /app

# Copy gradle wrapper first and download Gradle distribution (cached layer)
COPY gradle gradle
COPY gradlew .
RUN chmod +x gradlew && ./gradlew --version --no-daemon

# Download dependencies (cached layer - only re-runs if build.gradle changes)
COPY build.gradle settings.gradle ./
RUN ./gradlew dependencies --no-daemon || true

# Copy source and build
COPY src src
RUN ./gradlew bootJar --no-daemon -x test

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /app/build/libs/settlement-service.jar app.jar

EXPOSE 8081 2551 8558

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
