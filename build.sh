#!/usr/bin/env bash
set -euo pipefail

cd "$(dirname "$0")"

mvn -f commons/pom.xml clean install

# Microservicios: compilan, corren los tests y generan target/<servicio>.jar
mvn -f ms-carreras/pom.xml clean package
mvn -f ms-inscripciones/pom.xml clean package
mvn -f ms-pagos/pom.xml clean package
mvn -f ms-resultados/pom.xml clean package

# Gateway (no usa commons)
mvn -f api-gateway/pom.xml clean package

docker compose build
