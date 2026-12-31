# Etapa 1: compilación con Gradle
FROM eclipse-temurin:26-jdk AS builder
WORKDIR /app

COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN chmod +x ./gradlew

COPY src ./src
RUN ./gradlew bootJar --no-daemon

# Etapa 2: imagen ligera de ejecución (compatible con Docker y Cloudflare Containers)
FROM eclipse-temurin:26-jre
WORKDIR /app

RUN groupadd -r medibot && useradd -r -g medibot medibot
COPY --from=builder /app/build/libs/*.jar app.jar
RUN chown medibot:medibot app.jar

USER medibot

ENV PORT=8080
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"
EXPOSE 8080

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=$PORT -jar /app/app.jar"]
