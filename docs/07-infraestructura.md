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
- `db-carreras`, `db-inscripciones`, `db-pagos`, `db-resultados`, `keycloak-db`: PostgreSQL 18 con volumen y healthcheck (`pg_isready`). No publican puertos (D08). Para inspeccionar una base: `docker compose exec db-carreras psql -U carreras -d carreras`.
- `keycloak`: `start-dev --import-realm` con `keycloak/realm-export.json` montado en `/opt/keycloak/data/import`; admin inicial con `KC_BOOTSTRAP_ADMIN_USERNAME` y `KC_BOOTSTRAP_ADMIN_PASSWORD`. Puerto 8180. Healthcheck sobre `/health/ready` en el puerto de management 9000. `KC_HOSTNAME` fija el issuer de los tokens en `http://localhost:8180/realms/carreras`, también para los que se piden por la red interna.
- `ms-carreras`, `ms-inscripciones`, `ms-pagos`, `ms-resultados`: sin puertos publicados (D08). Escuchan en el 8080 dentro de la red y se llega a ellos solo por el gateway. Healthcheck sobre `/actuator/health` con bash, porque la imagen no trae curl. Con `server.forward-headers-strategy: framework` usan los `X-Forwarded-*` del gateway para armar sus URLs (el `Location` de un 201 y los enlaces de Swagger salen con `localhost:8080`).
- Usuarios de prueba con id fijo en `realm-export.json` (`11111111-...` ciclista1, `22222222-...` ciclista2, `33333333-...` ciclista3, `44444444-...` organizador1, `55555555-...` admin1): ese id es el `sub` del token y los datos iniciales de cada base lo usan. Si se cambia el realm, hay que reimportarlo: `docker compose down -v`.
- Validación del JWT en cada servicio: `issuer-uri` (el `iss` exigido, `http://localhost:8180/realms/carreras`) y `jwk-set-uri` (las claves públicas, en `http://keycloak:8080/...` dentro de Docker). Con los dos, el servicio no necesita llegar a `localhost:8180` desde el contenedor.
- Zona horaria: las imágenes de los servicios arrancan con `-Duser.timezone=America/Argentina/Cordoba` y los datos iniciales calculan "hoy" en hora de Córdoba (los contenedores están en UTC).
- `api-gateway`: Spring Cloud Gateway (Spring Cloud 2025.1.4, Boot 4.1.2), puerto 8080. Rutas a los 4 servicios y validación del JWT y del rol por ruta (`api-gateway/.../SeguridadConfig`). Swagger de cada servicio en `http://localhost:8080/docs/<carreras|inscripciones|pagos|resultados>/swagger-ui.html`. `trusted-proxies` (redes privadas y localhost): solo para esos orígenes agrega los `X-Forwarded-*`.
- `ngrok`: túnel con dominio fijo (`NGROK_DOMAIN`) hacia `api-gateway:8080`, inspector en `http://localhost:4040`. Mercado Pago llama a `https://<NGROK_DOMAIN>/api/pagos/webhook`.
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
5. `docker compose ps`: todo `healthy` (ngrok no tiene healthcheck: alcanza con `Up`). Desde cero tarda unos 2 minutos. Keycloak en `http://localhost:8180` (realm `carreras`), gateway en `http://localhost:8080`, Swagger de cada servicio publicado por el gateway.
6. Importar la colección de Postman y correr el flujo.

Detener: `docker compose down`. Reiniciar desde cero (borra datos): `docker compose down -v`.

## Demo completa por el gateway (PowerShell)
Todo va por `http://localhost:8080`: los microservicios ya no publican puertos. Comandos de a uno, para pegar en PowerShell (Windows PowerShell 5.1 o PowerShell 7) desde la raíz del repositorio, con los contenedores levantados (`docker compose ps`: todo `healthy`). Usa los datos iniciales de `docs/05-datos.md`. El cronometraje de la "Carrera UTN FRC" se puede hacer una sola vez: para repetir la demo desde cero, `docker compose down -v` y `docker compose up -d --wait`.

Los tokens duran 5 minutos: si una respuesta da 401, volver a pedirlos (paso 0.3).

### 0. Preparación
```powershell
# 0.1 Variables de .env (contraseña de prueba, secreto del chip, dominio de ngrok)
Get-Content .env | ForEach-Object { if ($_ -match '^\s*([^#=\s]+)\s*=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] } }

# 0.2 Funciones: token de usuario, token del chip y "Probar" (muestra código HTTP y cuerpo, también en errores)
$gw = 'http://localhost:8080'
$tokenUrl = 'http://localhost:8180/realms/carreras/protocol/openid-connect/token'
function Get-Token($usuario) {
  (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'password'; client_id = 'carreras-api';
    username = $usuario; password = $env:TEST_USER_PASSWORD }).access_token
}
function Get-TokenChip {
  (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'client_credentials';
    client_id = 'chip-cronometraje'; client_secret = $env:CHIP_CLIENT_SECRET }).access_token
}
function Probar($metodo, $ruta, $token, $cuerpo) {
  $headers = @{}
  if ($token) { $headers.Authorization = "Bearer $token" }
  try {
    $r = Invoke-WebRequest -UseBasicParsing -Method $metodo -Uri "$gw$ruta" -Headers $headers -ContentType 'application/json' -Body $cuerpo
    "$($r.StatusCode) $($r.Content)"
  } catch {
    $texto = $_.ErrorDetails.Message
    if (-not $texto) { $texto = (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd() }
    "$([int]$_.Exception.Response.StatusCode) $texto"
  }
}
function Cuerpo($respuesta) { $respuesta.Substring(4) | ConvertFrom-Json }

# 0.3 Tokens (repetir este paso si algo da 401 por token vencido)
$org = Get-Token organizador1; $adm = Get-Token admin1
$c1 = Get-Token ciclista1; $c2 = Get-Token ciclista2; $c3 = Get-Token ciclista3
$chip = Get-TokenChip
```

### 1. Visitante: carreras publicadas, sin token (F04)
```powershell
Probar GET /api/carreras
```

### 2. Organizador: circuito con OSRM, carrera, categoría, tanda y publicación (F02, F03)
```powershell
# 2.1 Circuito cerrado en el Parque Sarmiento: 201, distanciaKm 5.366 (de OSRM), Location en localhost:8080
$r = Probar POST /api/circuitos $org '{"nombre":"Vuelta al Parque","puntos":[{"latitud":-31.428116,"longitud":-64.187623},{"latitud":-31.432679,"longitud":-64.179404},{"latitud":-31.424677,"longitud":-64.176386},{"latitud":-31.428116,"longitud":-64.187623}]}'; $r
$circuito = (Cuerpo $r).id

# 2.2 Carrera en borrador dentro de 7 días
$fecha = (Get-Date).AddDays(7).ToString('yyyy-MM-dd')
$r = Probar POST /api/carreras $org "{`"circuitoId`":$circuito,`"nombre`":`"Demo`",`"fecha`":`"$fecha`",`"precio`":12000,`"tiempoLimiteMin`":180}"; $r
$carrera = (Cuerpo $r).id

# 2.3 Categoría de ciclista1 (varón de 26 años): Elite / Sub23
$r = Probar POST "/api/carreras/$carrera/categorias" $org '{"nombre":"Elite / Sub23","genero":"M","edadMin":19,"edadMax":29,"dorsalDesde":1,"dorsalHasta":99}'; $r
$categoria = (Cuerpo $r).id

# 2.4 Otra categoría superpuesta en edad y género: 422 (D22)
Probar POST "/api/carreras/$carrera/categorias" $org '{"nombre":"Sub30","genero":"M","edadMin":25,"edadMax":32,"dorsalDesde":700,"dorsalHasta":749}'

# 2.5 Tanda de las 09:00 con esa categoría
Probar POST "/api/carreras/$carrera/tandas" $org "{`"horaLargada`":`"09:00`",`"categoriaIds`":[$categoria]}"

# 2.6 Publicar: estado PUBLICADA, ya visible sin token
Probar PATCH "/api/carreras/$carrera/publicacion" $org
Probar GET "/api/carreras/$carrera"
```

### 3. Ciclista: inscripción (F05, RN01–RN05)
```powershell
# 3.1 Perfil propio (ya cargado en los datos iniciales)
Probar GET /api/ciclistas/me $c1

# 3.2 Inscribirse: 201 PENDIENTE_PAGO, categoría Elite / Sub23, dorsal 1, vence en 48 h
$r = Probar POST /api/inscripciones $c1 "{`"carreraId`":$carrera}"; $r
$inscripcion = (Cuerpo $r).id

# 3.3 Otra vez: 409, inscripción duplicada (RN03)
Probar POST /api/inscripciones $c1 "{`"carreraId`":$carrera}"
```

### 4. Pago con Mercado Pago y webhook (F06, F07, RN07, RN08)
```powershell
# 4.1 Generar el cobro: 201 PENDIENTE con linkPago (checkout de Mercado Pago)
$r = Probar POST /api/pagos $c1 "{`"inscripcionId`":$inscripcion}"; $r
$pago = (Cuerpo $r).id

# 4.2 Abrir el checkout y pagar con el usuario comprador de prueba y una tarjeta de prueba aprobada
Start-Process (Cuerpo $r).linkPago

# 4.3 Mercado Pago avisa a https://<NGROK_DOMAIN>/api/pagos/webhook (se ve en http://localhost:4040).
#     Unos segundos después: pago APROBADO e inscripción CONFIRMADA
$c1 = Get-Token ciclista1
Probar GET "/api/pagos/$pago" $c1
Probar GET "/api/inscripciones/$inscripcion" $c1

# 4.4 Webhook de un pago que Mercado Pago no conoce, por ngrok: 200, se ignora y queda en el log de ms-pagos (RN07)
(Invoke-WebRequest -UseBasicParsing -Method Post -Uri "https://$env:NGROK_DOMAIN/api/pagos/webhook?type=payment&data.id=1").StatusCode
```

### 5. Seguridad (RN20, comprobación C7)
```powershell
Probar POST /api/inscripciones $null '{"carreraId":3}'                                   # 401 sin token
Probar GET /api/inscripciones/mias ($c1.Substring(0, $c1.Length - 5) + 'xxxxx')         # 401 token alterado
Probar POST /api/lecturas $c1 '{}'                                                       # 403 un ciclista no manda lecturas
Probar GET /api/inscripciones/2 $c1                                                      # 403 inscripción de ciclista2
Probar PATCH /api/inscripciones/1/confirmacion $c1                                       # 403 endpoint interno (solo rol SERVICIO)
Probar PATCH /api/resultados/carreras/1/publicacion $org                                 # 403 solo el administrador publica
```

### 6. Cronometraje en vivo de la "Carrera UTN FRC" (F11–F13, comprobación C5)
Carrera 1, ciclistas 1, 2 y 3 confirmados, largada hoy a las 08:00. A completa el recorrido, B se saltea el checkpoint 2 y C abandona.
```powershell
$chip = Get-TokenChip
$hoy = (Get-Date).ToString('yyyy-MM-dd')
function Leer($ciclista, $lat, $lon, $hora) {
  Probar POST /api/lecturas $chip "{`"idCiclista`":$ciclista,`"latitud`":$lat,`"longitud`":$lon,`"hora`":`"${hoy}T${hora}-03:00`"}"
}
# A (ciclista1): salida, repetida, checkpoints y llegada en el mismo lugar que la salida
Leer 1 -31.428116 -64.187623 '08:00:10'     # 201 SALIDA
Leer 1 -31.428116 -64.187623 '08:00:40'     # 200 repetida, se ignora (RN14)
Leer 1 -31.432679 -64.179404 '08:04:00'     # 201 CHECKPOINT
Leer 1 -31.424677 -64.176386 '08:08:00'     # 201 CHECKPOINT
Leer 1 -31.428116 -64.187623 '08:12:30'     # 201 LLEGADA (RN13): 12:20, 26 km/h, VALIDADO
# B (ciclista2): sin el checkpoint 2
Leer 2 -31.428116 -64.187623 '08:00:05'
Leer 2 -31.432679 -64.179404 '08:04:30'
Leer 2 -31.428116 -64.187623 '08:13:00'     # LLEGADA: EN_REVISION, falta un checkpoint (RN16)
# C (ciclista3): salida y un checkpoint, sin llegada
Leer 3 -31.428116 -64.187623 '08:00:20'
Leer 3 -31.432679 -64.179404 '08:05:00'
Leer 3 -31.40 -64.15 '08:20:00'             # 422 lejos del circuito (RN12)
Leer 99 -31.428116 -64.187623 '08:00:00'    # 422 sin inscripción confirmada hoy (RN11)

# Preliminar: A 1.º, B EN_REVISION, C EN_CARRERA
$org = Get-Token organizador1
Probar GET /api/resultados/carreras/1/preliminar $org

# Cierre del cronometraje: C pasa a DNF (RN17)
Probar PATCH /api/resultados/carreras/1/cierre $org
```

### 7. Revisión y publicación (F14–F17, comprobación C6)
```powershell
$adm = Get-Token admin1
# 7.1 El tiempo de B, con sus lecturas y la inconsistencia
$r = Probar GET '/api/resultados/carreras/1/tiempos?estado=EN_REVISION' $adm; $r
$b = (Cuerpo $r)[0].id

# 7.2 Publicar con B en revisión: 409 (RN19)
Probar PATCH /api/resultados/carreras/1/publicacion $adm

# 7.3 El administrador valida a B (o corrige: .../correccion con {"llegada":"...","motivo":"..."}; o descarta: .../descarte)
Probar PATCH "/api/resultados/tiempos/$b/validacion" $adm '{"motivo":"Falla de la antena del checkpoint 2"}'

# 7.4 Publicar: 200. A 1.º, B 2.º con diferencia de 35 s, C DNF al final
Probar PATCH /api/resultados/carreras/1/publicacion $adm

# 7.5 Cualquier visitante, sin token (F17)
Probar GET /api/resultados/carreras/1
Probar GET /api/resultados/carreras/1/categorias/103
```

### 8. Cancelación sin reembolso (F09, RN09)
```powershell
# Inscripción 5: ciclista3 CONFIRMADO en la carrera en dos días (faltan menos de 72 h): CANCELADA, conReembolso false
$c3 = Get-Token ciclista3
Probar PATCH /api/inscripciones/5/cancelacion $c3
```

## Verificación de Keycloak
Desde la raíz del repositorio, con los contenedores levantados y `.env` creado. Primero en Git Bash:

```bash
docker compose ps    # todos tienen que estar (healthy)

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
docker compose ps    # todos tienen que estar (healthy)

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
Por el gateway (`localhost:8080`), con `.env` cargado y `TOKEN_URL` / `$tokenUrl` definidos como en la sección anterior. Swagger: `http://localhost:8080/docs/carreras/swagger-ui.html` (botón "Authorize" para pegar el token).

En Git Bash:

```bash
MS=http://localhost:8080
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
$ms = 'http://localhost:8080'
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

## Verificación de ms-inscripciones
Por el gateway (`localhost:8080`), con `.env` cargado y las funciones de la sección anterior (`token` / `Get-Token`, y `Probar` en PowerShell). Swagger: `http://localhost:8080/docs/inscripciones/swagger-ui.html`. Usa los datos iniciales de `docs/05-datos.md` (ciclista1 a 3 con perfil, carrera 3 con inscripciones abiertas, inscripciones 4 y 5).

En Git Bash:

```bash
MS=http://localhost:8080
C1=$(token ciclista1); C2=$(token ciclista2); C3=$(token ciclista3)
# Token de servicio de ms-pagos (client credentials, rol SERVICIO): el único que puede confirmar
PAGOS=$(curl -s -X POST "$TOKEN_URL" -d grant_type=client_credentials -d client_id=ms-pagos \
  -d "client_secret=$MS_PAGOS_CLIENT_SECRET" | sed -E 's/.*"access_token":"([^"]+)".*/\1/')
J='Content-Type: application/json'

# Perfil propio (F01): 200
curl -s -w "\n%{http_code}\n" $MS/api/ciclistas/me -H "Authorization: Bearer $C1"

# Sin token: 401
curl -s -w "\n%{http_code}\n" -X POST $MS/api/inscripciones -H "$J" -d '{"carreraId":3}'

# ciclista1 se inscribe en la carrera futura (3): 201, Location, PENDIENTE_PAGO, Elite / Sub23, dorsal y venceEn a 48 h
R=$(curl -s -X POST $MS/api/inscripciones -H "Authorization: Bearer $C1" -H "$J" -d '{"carreraId":3}'); echo "$R"
ID=$(echo "$R" | sed -E 's/^\{"id":([0-9]+).*/\1/')

# Otra vez: 409 (RN03, inscripción duplicada)
curl -s -w "\n%{http_code}\n" -X POST $MS/api/inscripciones -H "Authorization: Bearer $C1" -H "$J" -d '{"carreraId":3}'

# ciclista2 consulta la inscripción de ciclista1: 403 (RN20)
curl -s -w "\n%{http_code}\n" $MS/api/inscripciones/$ID -H "Authorization: Bearer $C2"

# Mis inscripciones (F18): 200
curl -s -w "\n%{http_code}\n" $MS/api/inscripciones/mias -H "Authorization: Bearer $C1"

# Confirmación interna (RN08): con token de usuario 403; con el de ms-pagos 200 CONFIRMADA; repetida, 200 sin cambios
curl -s -w "\n%{http_code}\n" -X PATCH $MS/api/inscripciones/$ID/confirmacion -H "Authorization: Bearer $C1"
curl -s -w "\n%{http_code}\n" -X PATCH $MS/api/inscripciones/$ID/confirmacion -H "Authorization: Bearer $PAGOS"
curl -s -w "\n%{http_code}\n" -X PATCH $MS/api/inscripciones/$ID/confirmacion -H "Authorization: Bearer $PAGOS"

# La 4 de los datos iniciales ya está VENCIDA (la venció la tarea programada al arrancar, RN06): confirmarla da 409
curl -s -w "\n%{http_code}\n" -X PATCH $MS/api/inscripciones/4/confirmacion -H "Authorization: Bearer $PAGOS"

# ciclista1 cancela la suya: CANCELADA con conReembolso true (estaba confirmada y faltan 30 días, RN09).
# Deja a ciclista1 sin inscripción activa en la carrera 3, así estos comandos se pueden repetir.
curl -s -w "\n%{http_code}\n" -X PATCH $MS/api/inscripciones/$ID/cancelacion -H "Authorization: Bearer $C1"

# ciclista3 cancela la 5 (carrera en dos días): CANCELADA con conReembolso false (faltan menos de 72 h).
# Solo funciona la primera vez (después da 409); para volver a los datos iniciales: docker compose down -v.
curl -s -w "\n%{http_code}\n" -X PATCH $MS/api/inscripciones/5/cancelacion -H "Authorization: Bearer $C3"

# ms-carreras detenido: 503 con el formato estándar y no se guarda nada
docker compose stop ms-carreras
curl -s -w "\n%{http_code}\n" -X POST $MS/api/inscripciones -H "Authorization: Bearer $C2" -H "$J" -d '{"carreraId":3}'
docker compose start ms-carreras
```

En PowerShell:

```powershell
$ms = 'http://localhost:8080'
$c1 = Get-Token ciclista1; $c2 = Get-Token ciclista2; $c3 = Get-Token ciclista3
# Token de servicio de ms-pagos (client credentials, rol SERVICIO): el único que puede confirmar
$pagos = (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'client_credentials';
  client_id = 'ms-pagos'; client_secret = $env:MS_PAGOS_CLIENT_SECRET }).access_token

Probar GET /api/ciclistas/me $c1                                   # 200, perfil propio (F01)
Probar POST /api/inscripciones $null '{"carreraId":3}'             # 401
$r = Probar POST /api/inscripciones $c1 '{"carreraId":3}'; $r      # 201, PENDIENTE_PAGO, categoría, dorsal, venceEn
$id = ($r.Substring(4) | ConvertFrom-Json).id
Probar POST /api/inscripciones $c1 '{"carreraId":3}'               # 409, duplicada (RN03)
Probar GET "/api/inscripciones/$id" $c2                            # 403, inscripción ajena (RN20)
Probar GET /api/inscripciones/mias $c1                             # 200 (F18)
Probar PATCH "/api/inscripciones/$id/confirmacion" $c1             # 403, token de usuario en endpoint interno
Probar PATCH "/api/inscripciones/$id/confirmacion" $pagos          # 200, CONFIRMADA (RN08)
Probar PATCH "/api/inscripciones/$id/confirmacion" $pagos          # 200, sin cambios (idempotente)
Probar PATCH /api/inscripciones/4/confirmacion $pagos              # 409, estaba VENCIDA (RN06, RN08)
Probar PATCH "/api/inscripciones/$id/cancelacion" $c1              # 200, CANCELADA, conReembolso true (RN09)
Probar PATCH /api/inscripciones/5/cancelacion $c3                  # 200, CANCELADA, conReembolso false (solo la primera vez)

docker compose stop ms-carreras
Probar POST /api/inscripciones $c2 '{"carreraId":3}'               # 503, ms-carreras no responde
docker compose start ms-carreras
```

### Prueba a mano en PowerShell: duplicados, propiedad, cancelación e inscripciones simultáneas
Bloque completo, para pegar en PowerShell desde la raíz del repositorio con los contenedores levantados. Datos iniciales usados: carrera 3 (Gran Fondo Córdoba, en 30 días, abierta), inscripción 5 (ciclista3, CONFIRMADA, carrera en 2 días), contraseña `prueba123` y secretos de `.env`.

```powershell
# 1. .env, URL de Keycloak y funciones auxiliares
Get-Content .env | ForEach-Object {
  if ($_ -match '^\s*([^#=\s]+)\s*=(.*)$') { Set-Item "env:$($Matches[1])" $Matches[2] }
}
$tokenUrl = 'http://localhost:8180/realms/carreras/protocol/openid-connect/token'
$ms = 'http://localhost:8080'
function Get-Token($usuario) {
  (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'password'; client_id = 'carreras-api';
    username = $usuario; password = $env:TEST_USER_PASSWORD }).access_token
}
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
    if (-not $texto) { $texto = (New-Object IO.StreamReader($respuesta.GetResponseStream())).ReadToEnd() }
    "$([int]$respuesta.StatusCode) $texto"
  }
}

# 2. Tokens de ciclista1 y ciclista2 (y ciclista3 y ms-pagos para las cancelaciones)
$c1 = Get-Token ciclista1
$c2 = Get-Token ciclista2
$c3 = Get-Token ciclista3
$pagos = (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'client_credentials';
  client_id = 'ms-pagos'; client_secret = $env:MS_PAGOS_CLIENT_SECRET }).access_token

# 3. ciclista2 se inscribe en la carrera futura (3): 201, PENDIENTE_PAGO, Elite / Sub23
$r = Probar POST /api/inscripciones $c2 '{"carreraId":3}'; $r
$id2 = ($r.Substring(4) | ConvertFrom-Json).id

# 4. La misma inscripción otra vez: 409 (RN03)
Probar POST /api/inscripciones $c2 '{"carreraId":3}'

# 5. ciclista1 consulta la inscripción de ciclista2: 403 (RN20)
Probar GET "/api/inscripciones/$id2" $c1

# 6a. Cancelación CON reembolso: ms-pagos confirma la de ciclista2 (como si hubiera pagado) y ciclista2 la cancela.
#     Faltan 30 días (>= 72 h): CANCELADA, conReembolso true. Libera a ciclista2: los pasos 3 a 6a se pueden repetir.
Probar PATCH "/api/inscripciones/$id2/confirmacion" $pagos
Probar PATCH "/api/inscripciones/$id2/cancelacion" $c2

# 6b. Cancelación SIN reembolso: ciclista3 cancela la 5 (CONFIRMADA, carrera en 2 días < 72 h): conReembolso false.
#     Solo la primera vez (después, 409); para volver al seed: docker compose down -v.
Probar PATCH /api/inscripciones/5/cancelacion $c3

# 7. Dos inscripciones casi al mismo tiempo (ciclista1 en la carrera 3): una 201 y la otra 409, nunca 500.
#    Cada job espera hasta el mismo instante y recién ahí hace el POST.
#    El 409 dice "simultánea" si chocaron contra el índice único, o "Ya tiene una inscripción activa" si una llegó
#    después de que la otra se guardó (RN03): las dos son correctas.
$inicio = (Get-Date).AddSeconds(5)
$jobs = 1..2 | ForEach-Object {
  Start-Job -ArgumentList $c1, $inicio -ScriptBlock {
    param($token, $inicio)
    while ((Get-Date) -lt $inicio) { Start-Sleep -Milliseconds 5 }
    try {
      $r = Invoke-WebRequest -UseBasicParsing -Method Post -Uri 'http://localhost:8080/api/inscripciones' `
        -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' -Body '{"carreraId":3}'
      "$($r.StatusCode) $($r.Content)"
    } catch {
      $texto = $_.ErrorDetails.Message
      if (-not $texto) { $texto = (New-Object IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd() }
      "$([int]$_.Exception.Response.StatusCode) $texto"
    }
  }
}
$jobs | Wait-Job | Receive-Job
$jobs | Remove-Job

# Limpieza para poder repetir el paso 7: ciclista1 cancela la inscripción que quedó activa
$mia = (Invoke-RestMethod -Uri "$ms/api/inscripciones/mias" -Headers @{ Authorization = "Bearer $c1" }) |
  Where-Object { $_.carreraId -eq 3 -and $_.estado -eq 'PENDIENTE_PAGO' }
Probar PATCH "/api/inscripciones/$($mia.id)/cancelacion" $c1
```

## Verificación de ms-pagos
Por el gateway (`localhost:8080`), con `.env` cargado (`MP_ACCESS_TOKEN`, `NGROK_AUTHTOKEN` y `NGROK_DOMAIN` completos) y las funciones `Get-Token` y `Probar` de las secciones anteriores. Swagger: `http://localhost:8080/docs/pagos/swagger-ui.html`. Inspector de ngrok (avisos que llegan de Mercado Pago): `http://localhost:4040`.

```powershell
$c1 = Get-Token ciclista1; $c2 = Get-Token ciclista2
# 1. ciclista1 se inscribe en la carrera 3: 201 PENDIENTE_PAGO
$id = ((Probar POST /api/inscripciones $c1 '{"carreraId":3}').Substring(4) | ConvertFrom-Json).id
Probar POST /api/pagos $null "{`"inscripcionId`":$id}"          # 401
Probar POST /api/pagos $c2 "{`"inscripcionId`":$id}"            # 403, inscripción ajena
$r = Probar POST /api/pagos $c1 "{`"inscripcionId`":$id}"; $r   # 201, PENDIENTE y linkPago (init_point de Mercado Pago)
Probar POST /api/pagos $c1 '{"inscripcionId":1}'                # 409, la 1 ya está CONFIRMADA
# 2. Abrir linkPago en el navegador y pagar con un usuario comprador de prueba (tarjeta de prueba aprobada).
#    Mercado Pago avisa a https://$env:NGROK_DOMAIN/api/pagos/webhook (se ve en el inspector de ngrok).
# 3. El pago queda APROBADO y la inscripción CONFIRMADA:
$pago = ($r.Substring(4) | ConvertFrom-Json).id
Probar GET "/api/pagos/$pago" $c1                               # estado APROBADO
Probar GET "/api/inscripciones/$id" $c1   # estado CONFIRMADA
# Webhook de un pago que Mercado Pago no conoce, vía ngrok: 200, se ignora y queda en el log
Invoke-WebRequest -UseBasicParsing -Method Post -Uri "https://$env:NGROK_DOMAIN/api/pagos/webhook?type=payment&data.id=1"
```

## Verificación de ms-resultados
Por el gateway (`localhost:8080`), con `.env` cargado y las funciones `Get-Token` y `Probar`. Swagger: `http://localhost:8080/docs/resultados/swagger-ui.html`. Usa la "Carrera UTN FRC" de los datos iniciales (carrera 1, ciclistas 1 a 3, largada 08:00). Es la comprobación C5 + C6 de `docs/08-pruebas.md`. Se puede hacer una sola vez: para repetirla, `docker compose down -v`.

```powershell
$ms = 'http://localhost:8080'
$org = Get-Token organizador1; $adm = Get-Token admin1; $c1 = Get-Token ciclista1
$chip = (Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'client_credentials';
  client_id = 'chip-cronometraje'; client_secret = $env:CHIP_CLIENT_SECRET }).access_token
$hoy = (Get-Date).ToString('yyyy-MM-dd')
function Leer($token, $ciclista, $lat, $lon, $hora) {
  Probar POST /api/lecturas $token "{`"idCiclista`":$ciclista,`"latitud`":$lat,`"longitud`":$lon,`"hora`":`"${hoy}T${hora}-03:00`"}"
}
$s = @(-31.428116, -64.187623); $p1 = @(-31.432679, -64.179404); $p2 = @(-31.424677, -64.176386)

Leer $c1 1 $s[0] $s[1] '08:00:10'       # 403: un ciclista no manda lecturas (RN20)
# A (ciclista1): completo, 12:20 a 26 km/h -> VALIDADO
Leer $chip 1 $s[0] $s[1] '08:00:10'     # 201 SALIDA
Leer $chip 1 $s[0] $s[1] '08:00:40'     # 200 repetida: se ignora (RN14)
Leer $chip 1 $p1[0] $p1[1] '08:04:00'   # 201 CHECKPOINT
Leer $chip 1 $p2[0] $p2[1] '08:08:00'   # 201 CHECKPOINT
Leer $chip 1 $s[0] $s[1] '08:12:30'     # 201 LLEGADA (mismo lugar que la salida, RN13)
# B (ciclista2): sin el checkpoint 2 -> EN_REVISION (RN16)
Leer $chip 2 $s[0] $s[1] '08:00:05'
Leer $chip 2 $p1[0] $p1[1] '08:04:30'
Leer $chip 2 $s[0] $s[1] '08:13:00'
# C (ciclista3): salida y un checkpoint, sin llegada -> DNF al cerrar (RN17)
Leer $chip 3 $s[0] $s[1] '08:00:20'
Leer $chip 3 $p1[0] $p1[1] '08:05:00'
Leer $chip 3 -31.40 -64.15 '08:20:00'   # 422 lejos del circuito (RN12)
Leer $chip 99 $s[0] $s[1] '08:00:00'    # 422 sin inscripción confirmada hoy (RN11)

Probar GET /api/resultados/carreras/1/preliminar $org        # A 1.º; B EN_REVISION; C EN_CARRERA
Probar PATCH /api/resultados/carreras/1/cierre $org          # 200: C pasa a DNF
$b = ((Probar GET '/api/resultados/carreras/1/tiempos?estado=EN_REVISION' $adm).Substring(4) | ConvertFrom-Json)[0].id
Probar PATCH /api/resultados/carreras/1/publicacion $org     # 403, solo el administrador
Probar PATCH /api/resultados/carreras/1/publicacion $adm     # 409, B sigue EN_REVISION (RN19)
Probar PATCH "/api/resultados/tiempos/$b/validacion" $adm '{"motivo":"Falla de la antena del checkpoint 2"}'   # 200 VALIDADO
Probar PATCH /api/resultados/carreras/1/publicacion $adm     # 200: A 1.º, B 2.º con diferencias, C DNF al final
Probar GET /api/resultados/carreras/1 $null                  # 200 sin token (F17)
```

Para corregir en vez de validar: `Probar PATCH "/api/resultados/tiempos/$b/correccion" $adm "{`"llegada`":`"${hoy}T08:14:00-03:00`",`"motivo`":`"...`"}"`. Para descartar: `.../descarte` con `{"motivo":"..."}` (figura como DNF).

Para la defensa: `docker compose pull` y build previos (conexión lenta en la facultad); si hace falta, `docker save` de las imágenes. Si algo no corre, mostrar los comandos de los pasos 3 a 5.
