# Tecnologías, configuración y arranque

## Versiones
| Componente | Versión |
|---|---|
| Java | 25 (LTS); imagen base `eclipse-temurin:25-jre` |
| Spring Boot | 4.1.2 (fallback 4.1.1) |
| Spring Cloud (gateway) | 2025.1.x |
| springdoc-openapi | versión compatible con Boot 4 (verificar) |
| Maven | 3.9 |
| PostgreSQL | 18 (`postgres:18`; volumen en `/var/lib/postgresql`) |
| Keycloak | 26.8 (`quay.io/keycloak/keycloak:26.8`) |
| Docker | Engine + Compose v2 |
| ngrok | imagen `ngrok/ngrok` |
| APIs externas | Mercado Pago (sandbox), OSRM público (`router.project-osrm.org`) |
| Pruebas | JUnit 5, Postman + Newman |

## Contenedores (docker-compose.yml)
- `carreras-db`, `inscripciones-db`, `pagos-db`, `resultados-db`, `keycloak-db`: PostgreSQL 18 con volumen y healthcheck (`pg_isready`).
- `keycloak`: `start-dev --import-realm` con `keycloak/realm-export.json` montado en `/opt/keycloak/data/import`; admin inicial con `KC_BOOTSTRAP_ADMIN_USERNAME` y `KC_BOOTSTRAP_ADMIN_PASSWORD`. Puerto 8180.
- `ms-carreras`, `ms-inscripciones`, `ms-pagos`, `ms-resultados`: sin puertos publicados.
- `api-gateway`: puerto 8080.
- `ngrok`: túnel al gateway con dominio fijo.
- Orden con `depends_on` + `condition: service_healthy`: bases → Keycloak → microservicios → gateway → ngrok. Red interna común; los servicios se llaman por nombre (`http://ms-carreras:8080`).

## Configuración por entorno
- `application.yml` con valores por defecto en cada servicio.
- Perfil **local** (por defecto): servicio ejecutado desde el IDE contra contenedores en localhost.
- Perfil **docker**: `SPRING_PROFILES_ACTIVE=docker` en la compose, con nombres de servicio.
- Secretos y valores variables por variables de entorno en `.env` (no versionado), a partir de `.env.example`:
  - credenciales de cada base;
  - admin inicial de Keycloak, `KEYCLOAK_ISSUER_URI`, secretos de clientes de servicio y del chip;
  - `MP_ACCESS_TOKEN` (sandbox);
  - `NGROK_AUTHTOKEN`, `NGROK_DOMAIN`;
  - `OSRM_URL`;
  - parámetros de negocio (48 h, 72 h, 50 m, 5–60 km/h, 24 h) con valores por defecto.

## Archivos del repositorio
| Archivo | Para qué |
|---|---|
| `docker-compose.yml` | Contenedores, redes, volúmenes, healthchecks y orden de arranque |
| `.env.example` | Plantilla de variables de entorno |
| `build.sh` | `mvn install` de commons → `mvn package` de servicios y gateway → `docker compose build` |
| `Dockerfile` (cada servicio y gateway) | Desde `eclipse-temurin:25-jre`, copia el JAR compilado |
| `application.yml`, `application-docker.yml` | Configuración por perfil |
| `keycloak/realm-export.json` | Realm con roles (CICLISTA, ORGANIZADOR, ADMIN, CHIP, SERVICIO), clientes y usuarios de prueba |
| Scripts SQL | Índices únicos parciales y datos iniciales |
| `docs/postman/` | Colección y entorno |
| `README.md` | Requisitos, arranque y tokens de prueba |

## Arranque
Requisitos: Docker con Compose v2, JDK 25, Maven 3.9.
1. Clonar el repositorio.
2. `cp .env.example .env` y completar (Mercado Pago sandbox, ngrok).
3. `./build.sh` (compila, corre tests y construye imágenes).
4. `docker compose up -d`.
5. `docker compose ps`: todo `healthy`. Keycloak en `http://localhost:8180` (realm `carreras`), gateway en `http://localhost:8080`, Swagger de cada servicio publicado por el gateway.
6. Importar la colección de Postman y correr el flujo.

Detener: `docker compose down`. Reiniciar desde cero (borra datos): `docker compose down -v`.

Para la defensa: `docker compose pull` y build previos (conexión lenta en la facultad); si hace falta, `docker save` de las imágenes. Si algo no corre, mostrar los comandos de los pasos 3 a 5.
