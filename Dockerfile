 # Multi-stage Dockerfile for GREENPULSE Backend (Java 21 + Spring Boot)
# Optimized slim runtime image to minimize container footprint and CI transfer energy.
FROM maven:3.9.9-eclipse-temurin-21-alpine AS builder
WORKDIR /build
COPY backend/pom.xml .
RUN mvn dependency:go-offline -B
COPY backend/src ./src
RUN mvn clean package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S greenpulse && adduser -S greenpulse -G greenpulse
COPY --from=builder /build/target/greenpulse-backend-*.jar /app/app.jar
RUN chown -R greenpulse:greenpulse /app
USER greenpulse
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
