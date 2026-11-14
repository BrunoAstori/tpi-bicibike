# Solo copia el JAR ya compilado por build.sh (D12).
FROM eclipse-temurin:25-jre
WORKDIR /app
COPY target/ms-inscripciones.jar app.jar
EXPOSE 8080
# Hora de Córdoba: el contenedor está en UTC y "hoy" sería mañana desde las 21 h.
ENTRYPOINT ["java", "-Duser.timezone=America/Argentina/Cordoba", "-jar", "app.jar"]
