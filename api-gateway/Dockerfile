# Solo copia el JAR ya compilado por build.sh (D12).
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY target/api-gateway.jar app.jar
EXPOSE 8080
# Hora de Córdoba, igual que los servicios (solo afecta a los logs).
ENTRYPOINT ["java", "-Duser.timezone=America/Argentina/Cordoba", "-jar", "app.jar"]
