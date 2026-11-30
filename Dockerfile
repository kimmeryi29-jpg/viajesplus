# ViajesPlus · imagen de la aplicación (T001)
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 viajes
COPY --from=build /app/target/viajesplus-*.jar app.jar
USER viajes
EXPOSE 8080
ENV SPRING_PROFILES_ACTIVE=postgres
# Ajustado al plan gratis de Render (512 MB)
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-XX:+UseSerialGC", "-Xss512k", "-XX:TieredStopAtLevel=1", "-jar", "/app/app.jar"]
