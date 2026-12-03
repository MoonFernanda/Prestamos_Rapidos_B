# ---------- Etapa 1: compilar con Maven ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q clean package -DskipTests

# ---------- Etapa 2: imagen liviana solo con Java 17 ----------
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --create-home appuser && mkdir -p /data/documentos && chown -R appuser /data /app
COPY --from=build /app/target/*.jar app.jar
USER appuser

# Render inyecta la variable PORT; application.properties la lee (server.port=${PORT:8080})
EXPOSE 8080

# Memoria ajustada para el plan gratuito de Render (512 MB):
# recolector SerialGC y compilación rápida para gastar menos RAM y arrancar antes.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Duser.timezone=America/Lima"
ENV DOCUMENTOS_DIRECTORIO=/data/documentos

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]

