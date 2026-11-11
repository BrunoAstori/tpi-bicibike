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
- `ms-carreras`, `ms-inscripciones`, `ms-pagos`, `ms-resultados`: sin puertos publicados. Escuchan en el 8080 dentro de la red. Healthcheck sobre `/actuator/health` con bash, porque la imagen no trae curl. Hasta la etapa 7, `ms-carreras` publica `127.0.0.1:8081` para probarlo sin gateway.
- Validación del JWT en cada servicio: `issuer-uri` (el `iss` exigido, `http://localhost:8180/realms/carreras`) y `jwk-set-uri` (las claves públicas, en `http://keycloak:8080/...` dentro de Docker). Con los dos, el servicio no necesita llegar a `localhost:8180` desde el contenedor.
- Zona horaria: las imágenes de los servicios arrancan con `-Duser.timezone=America/Argentina/Cordoba` y los datos iniciales calculan "hoy" en hora de Córdoba (los contenedores están en UTC).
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

## Verificación de ms-carreras
Directo contra el servicio (`127.0.0.1:8081`, hasta la etapa 7), con `.env` cargado y `TOKEN_URL` / `$tokenUrl` definidos como en la sección anterior. Swagger: `http://localhost:8081/swagger-ui.html` (botón "Authorize" para pegar el token).

En Git Bash:

```bash
MS=http://localhost:8081
token() { curl -s -X POST "$TOKEN_URL" -d grant_type=password -d client_id=carreras-api \
  -d username=$1 -d "password=$TEST_USER_PASSWORD" | sed -E 's/.*"access_token":"([^"]+)".*/\1/'; }
ORG=$(token organizador1); CIC=$(token ciclista1)
PUNTOS='[{"latitud":-31.428116,"longitud":-64.187623},{"latitud":-31.432679,"longitud":-64.179404},
         {"latitud":-31.424677,"longitud":-64.176386},{"latitud":-31.428116,"longitud":-64.187623}]'

# Sin token: 401 con el JSON de error estándar
curl -s -w "\n%{http_code}\n" -X POST $MS/api/circuitos -H 'Content-Type: application/json' -d '{}'

# ciclista1 en un endpoint de organizador: 403
curl -s -w "\n%{http_code}\n" -X POST $MS/api/circuitos -H "Authorization: Bearer $CIC" \
  -H 'Content-Type: application/json' -d '{}'

# organizador1 crea un circuito con OSRM real: 201, Location y distanciaKm 5.366
curl -s -i -X POST $MS/api/circuitos -H "Authorization: Bearer $ORG" -H 'Content-Type: application/json' \
  -d "{\"nombre\":\"Vuelta al Parque\",\"puntos\":$PUNTOS}"

# Punto en el mar: 502 (OSRM lo pega a una calle a kilómetros; el circuito no se guarda)
curl -s -w "\n%{http_code}\n" -X POST $MS/api/circuitos -H "Authorization: Bearer $ORG" -H 'Content-Type: application/json' \
  -d '{"nombre":"Mar","puntos":[{"latitud":-35,"longitud":-40},{"latitud":-31.428116,"longitud":-64.187623}]}'

# Carrera en borrador sobre el circuito 1, una categoría (201) y otra superpuesta (422, D22)
CARRERA=$(curl -s -X POST $MS/api/carreras -H "Authorization: Bearer $ORG" -H 'Content-Type: application/json' \
  -d "{\"circuitoId\":1,\"nombre\":\"Prueba\",\"fecha\":\"$(date -d '+7 days' +%F)\",\"precio\":12000,\"tiempoLimiteMin\":180}" \
  | sed -E 's/^\{"id":([0-9]+).*/\1/')
curl -s -w "\n%{http_code}\n" -X POST $MS/api/carreras/$CARRERA/categorias -H "Authorization: Bearer $ORG" \
  -H 'Content-Type: application/json' \
  -d '{"nombre":"Elite / Sub23","genero":"M","edadMin":19,"edadMax":29,"dorsalDesde":1,"dorsalHasta":99}'
curl -s -w "\n%{http_code}\n" -X POST $MS/api/carreras/$CARRERA/categorias -H "Authorization: Bearer $ORG" \
  -H 'Content-Type: application/json' \
  -d '{"nombre":"Sub30","genero":"M","edadMin":25,"edadMax":32,"dorsalDesde":700,"dorsalHasta":749}'

# Consulta pública, sin token: las tres carreras de los datos iniciales (y las que se publiquen)
curl -s $MS/api/carreras
```

En PowerShell:

```powershell
$ms = 'http://localhost:8081'
function Get-Token($usuario) {
  (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'password'; client_id = 'carreras-api';
    username = $usuario; password = $env:TEST_USER_PASSWORD }).access_token
}
# Muestra el código HTTP y el cuerpo, también cuando la respuesta es un error
function Probar($metodo, $ruta, $token, $cuerpo) {
  $headers = @{}
  if ($token) { $headers.Authorization = "Bearer $token" }
  try {
    $r = Invoke-WebRequest -UseBasicParsing -Method $metodo -Uri "$ms$ruta" -Headers $headers `
      -ContentType 'application/json' -Body $cuerpo
    "$($r.StatusCode) $($r.Content)"
  } catch {
    $respuesta = $_.Exception.Response
    $texto = $_.ErrorDetails.Message
    # Windows PowerShell 5.1 lo deja vacío si la respuesta viene por partes (chunked): se lee del stream
    if (-not $texto) { $texto = (New-Object IO.StreamReader($respuesta.GetResponseStream())).ReadToEnd() }
    "$([int]$respuesta.StatusCode) $texto"
  }
}
$org = Get-Token organizador1; $cic = Get-Token ciclista1
$puntos = '[{"latitud":-31.428116,"longitud":-64.187623},{"latitud":-31.432679,"longitud":-64.179404},' +
          '{"latitud":-31.424677,"longitud":-64.176386},{"latitud":-31.428116,"longitud":-64.187623}]'

Probar POST /api/circuitos $null '{}'                                        # 401
Probar POST /api/circuitos $cic '{}'                                         # 403
Probar POST /api/circuitos $org "{`"nombre`":`"Vuelta al Parque`",`"puntos`":$puntos}"   # 201, distanciaKm 5.366
Probar POST /api/circuitos $org '{"nombre":"Mar","puntos":[{"latitud":-35,"longitud":-40},{"latitud":-31.428116,"longitud":-64.187623}]}'  # 502

$fecha = (Get-Date).AddDays(7).ToString('yyyy-MM-dd')
$carrera = (Probar POST /api/carreras $org "{`"circuitoId`":1,`"nombre`":`"Prueba`",`"fecha`":`"$fecha`",`"precio`":12000,`"tiempoLimiteMin`":180}").Substring(4) | ConvertFrom-Json
Probar POST "/api/carreras/$($carrera.id)/categorias" $org '{"nombre":"Elite / Sub23","genero":"M","edadMin":19,"edadMax":29,"dorsalDesde":1,"dorsalHasta":99}'  # 201
Probar POST "/api/carreras/$($carrera.id)/categorias" $org '{"nombre":"Sub30","genero":"M","edadMin":25,"edadMax":32,"dorsalDesde":700,"dorsalHasta":749}'        # 422 (D22)
Probar GET /api/carreras                                                     # 200, sin token
```

Para la defensa: `docker compose pull` y build previos (conexión lenta en la facultad); si hace falta, `docker save` de las imágenes. Si algo no corre, mostrar los comandos de los pasos 3 a 5.
