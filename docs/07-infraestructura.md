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
- `db-carreras`, `db-inscripciones`, `db-pagos`, `db-resultados`, `keycloak-db`: PostgreSQL 18 con volumen y healthcheck (`pg_isready`). Hasta la etapa 7 las cuatro bases de los microservicios publican en `127.0.0.1` los puertos 5433 (carreras), 5434 (inscripciones), 5435 (pagos) y 5436 (resultados), solo para inspeccionarlas; `keycloak-db` no publica ninguno.
- `keycloak`: `start-dev --import-realm` con `keycloak/realm-export.json` montado en `/opt/keycloak/data/import`; admin inicial con `KC_BOOTSTRAP_ADMIN_USERNAME` y `KC_BOOTSTRAP_ADMIN_PASSWORD`. Puerto 8180. Healthcheck sobre `/health/ready` en el puerto de management 9000. `KC_HOSTNAME` fija el issuer de los tokens en `http://localhost:8180/realms/carreras`, también para los que se piden por la red interna.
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

## Verificación de Keycloak
Desde la raíz del repositorio, con los contenedores levantados y `.env` creado. Primero en Git Bash:

```bash
docker compose ps    # los seis servicios tienen que estar (healthy)

set -a; source .env; set +a
TOKEN_URL=$KEYCLOAK_URL/realms/carreras/protocol/openid-connect/token

# Token de usuario (password grant). Muestra realm_access.roles del JWT: se espera ["CICLISTA"]
curl -s -X POST "$TOKEN_URL" -d grant_type=password -d client_id=carreras-api \
  -d username=ciclista1 -d "password=$TEST_USER_PASSWORD" \
  | sed -E 's/.*"access_token":"([^"]+)".*/\1/' | cut -d. -f2 | tr '_-' '/+' \
  | base64 -di 2>/dev/null | grep -o '"realm_access":{[^}]*}'

# Token del chip (client credentials). Se espera ["CHIP"]
curl -s -X POST "$TOKEN_URL" -d grant_type=client_credentials -d client_id=chip-cronometraje \
  -d "client_secret=$CHIP_CLIENT_SECRET" \
  | sed -E 's/.*"access_token":"([^"]+)".*/\1/' | cut -d. -f2 | tr '_-' '/+' \
  | base64 -di 2>/dev/null | grep -o '"realm_access":{[^}]*}'

# Contraseña incorrecta: se espera 400 (invalid_grant)
curl -s -o /dev/null -w "%{http_code}\n" -X POST "$TOKEN_URL" -d grant_type=password \
  -d client_id=carreras-api -d username=ciclista1 -d password=incorrecta
```

Los mismos comandos en PowerShell (Windows PowerShell 5.1 o PowerShell 7):

```powershell
docker compose ps    # los seis servicios tienen que estar (healthy)

# Carga .env en variables de entorno (ignora comentarios y líneas vacías)
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=\s]+)\s*=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] }
}
$tokenUrl = "$env:KEYCLOAK_URL/realms/carreras/protocol/openid-connect/token"

# Devuelve realm_access.roles del access_token (el JWT viene en base64url sin relleno)
function Get-Roles($cuerpo) {
  $token = (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body $cuerpo).access_token
  $payload = $token.Split('.')[1].Replace('-', '+').Replace('_', '/')
  $payload += '=' * ((4 - $payload.Length % 4) % 4)
  $json = [Text.Encoding]::UTF8.GetString([Convert]::FromBase64String($payload)) | ConvertFrom-Json
  $json.realm_access.roles
}

# Token de usuario (password grant). Se espera CICLISTA
Get-Roles @{ grant_type = 'password'; client_id = 'carreras-api'; username = 'ciclista1'; password = $env:TEST_USER_PASSWORD }

# Token del chip (client credentials). Se espera CHIP
Get-Roles @{ grant_type = 'client_credentials'; client_id = 'chip-cronometraje'; client_secret = $env:CHIP_CLIENT_SECRET }

# Contraseña incorrecta: se espera 400 (invalid_grant)
try {
  Invoke-WebRequest -UseBasicParsing -Method Post -Uri $tokenUrl `
    -Body @{ grant_type = 'password'; client_id = 'carreras-api'; username = 'ciclista1'; password = 'incorrecta' }
} catch { $_.Exception.Response.StatusCode.value__ }
```

Para comprobar que el realm se importa solo: `docker compose down -v`, `docker compose up -d --wait` y repetir los comandos.

Para la defensa: `docker compose pull` y build previos (conexión lenta en la facultad); si hace falta, `docker save` de las imágenes. Si algo no corre, mostrar los comandos de los pasos 3 a 5.
