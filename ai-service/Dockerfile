FROM gradle:9.4-jdk21 AS builder
WORKDIR /home/app
COPY --chown=gradle:gradle . .
RUN chmod +x ./gradlew && ./gradlew clean bootJar --no-daemon

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /home/app/build/libs/*.jar /app/app.jar
EXPOSE 8086
EXPOSE 9091
ENV JAVA_OPTS="-Xms256m -Xmx512m"
HEALTHCHECK --interval=30s --timeout=5s --start-period=20s \
  CMD wget --quiet --tries=1 --spider http://localhost:8086/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/app.jar"]
