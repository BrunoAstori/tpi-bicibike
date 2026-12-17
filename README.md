# Sistema de Gestión de Carreras de Ciclismo

Trabajo práctico integrador de Backend de Aplicaciones (UTN FRC, 2026).

## 1. Qué es

Es el backend de un sistema para organizar carreras de ciclismo en calle. El organizador publica la carrera con su recorrido, sus categorías y sus horarios de largada. Los ciclistas se inscriben y pagan. El día de la carrera, un chip en cada bicicleta envía lecturas y el sistema calcula los tiempos solo, sin cronometrista. Al final, un administrador revisa los casos dudosos y publica los resultados.

No tiene pantallas: se usa con Swagger, Postman o comandos de PowerShell.

El proceso central es:

1. **Inscripción**: el ciclista se inscribe y el sistema le asigna categoría (por edad y género) y número de dorsal.
2. **Pago**: paga con Mercado Pago (modo de prueba). Mercado Pago avisa al sistema y la inscripción queda confirmada.
3. **Cronometraje con chip**: el chip envía el id del ciclista, su posición y la hora. El sistema reconoce si es la salida, un punto de control intermedio (checkpoint) o la llegada, y calcula el tiempo.
4. **Resultados**: el sistema arma la clasificación por categoría. Los tiempos dudosos (por ejemplo, un checkpoint sin lectura) los revisa un administrador antes de publicar. Cualquier persona puede consultar los resultados publicados.

## 2. Arquitectura

Son cuatro microservicios Spring Boot, cada uno con su propia base de datos PostgreSQL, más un gateway y Keycloak. Todo corre con Docker Compose.

| Componente | Qué hace |
|---|---|
| **api-gateway** | Única puerta de entrada (puerto 8080). Envía cada pedido al microservicio que corresponde y controla el token y el rol del usuario. |
| **ms-carreras** | Circuitos, carreras, categorías y tandas de largada. Traza el recorrido por calles con OSRM, un servicio público de mapas, que también da la distancia. |
| **ms-inscripciones** | Perfil del ciclista e inscripciones: categoría, dorsal, vencimiento a las 48 h si no se paga y cancelación. |
| **ms-pagos** | Cobro con Mercado Pago y recepción del aviso de pago (webhook). |
| **ms-resultados** | Lecturas del chip, tiempos, revisión de tiempos dudosos, clasificación y publicación. |
| **Keycloak** | Usuarios, contraseñas y roles. Entrega los tokens (JWT) que se usan en cada pedido. |
| **PostgreSQL** | Una base por microservicio. Ningún servicio lee la base de otro: se piden los datos por API. |
| **ngrok** | Da una dirección pública fija para que Mercado Pago pueda avisar los pagos al gateway. |

Diagrama de contenedores (C4, nivel 2): [`docs/diagramas/c2-contenedores.puml`](docs/diagramas/c2-contenedores.puml) (versión gráfica en [`docs/diagramas/c4-carreras-ciclismo.drawio`](docs/diagramas/c4-carreras-ciclismo.drawio)). Explicación completa en [`docs/03-arquitectura.md`](docs/03-arquitectura.md).

## 3. Requisitos

- **Docker Desktop** (con Docker Compose v2), abierto antes de empezar.
- **JDK 25**.
- **Maven 3.9**.
- **Git Bash**, en Windows: el script de compilación (`build.sh`) es de bash.
- **Mercado Pago**: una cuenta de desarrollador con credenciales de prueba (un *access token* de prueba) y un usuario comprador de prueba para pagar.
- **ngrok**: una cuenta gratuita con su *authtoken* y un dominio fijo (ngrok da uno gratis).
- **Postman** o **Node.js** (para Newman), si se quiere correr la colección de pruebas.

## 4. Cómo levantarlo desde cero

1. Clonar el repositorio y entrar a la carpeta:
   ```bash
   git clone <url-del-repositorio>
   cd tpi-bicibike
   ```
2. Crear el archivo de configuración a partir del ejemplo:
   ```bash
   cp .env.example .env
   ```
   Completar en `.env` estos tres valores (el resto ya trae valores que sirven para probar):
   - `MP_ACCESS_TOKEN`: el access token de prueba de Mercado Pago.
   - `NGROK_AUTHTOKEN`: el authtoken de ngrok.
   - `NGROK_DOMAIN`: el dominio fijo de ngrok, sin `https://` (por ejemplo `mi-dominio.ngrok-free.app`).

   El archivo `.env` no se sube al repositorio: tiene secretos.
3. Compilar, correr los tests y construir las imágenes, **en Git Bash**:
   ```bash
   ./build.sh
   ```
   La primera vez tarda varios minutos, porque Maven y Docker descargan dependencias.
4. Levantar todo:
   ```bash
   docker compose up -d
   ```
5. Esperar a que todo esté listo:
   ```bash
   docker compose ps
   ```
   Repetir hasta que todos los contenedores digan `healthy` (ngrok dice solo `Up`, y está bien). Desde cero tarda unos 2 minutos. También se puede usar `docker compose up -d --wait`, que espera solo.

## 5. URLs útiles

| Qué | Dirección |
|---|---|
| Gateway (todas las APIs) | http://localhost:8080 |
| Consola de Keycloak | http://localhost:8180 (usuario y contraseña de administrador: `KC_BOOTSTRAP_ADMIN_*` en `.env`) |
| Swagger de ms-carreras | http://localhost:8080/docs/carreras/swagger-ui.html |
| Swagger de ms-inscripciones | http://localhost:8080/docs/inscripciones/swagger-ui.html |
| Swagger de ms-pagos | http://localhost:8080/docs/pagos/swagger-ui.html |
| Swagger de ms-resultados | http://localhost:8080/docs/resultados/swagger-ui.html |
| Inspector de ngrok (avisos de Mercado Pago) | http://localhost:4040 |

En Swagger, el botón **Authorize** permite pegar un token para probar los endpoints protegidos.

## 6. Usuarios de prueba

Vienen cargados en Keycloak. La contraseña de todos está en `.env.example` (variable `TEST_USER_PASSWORD`).

| Usuario | Rol | Para qué sirve |
|---|---|---|
| `ciclista1`, `ciclista2`, `ciclista3` | Ciclista | Inscribirse, pagar, ver y cancelar sus inscripciones. Ya tienen el perfil completo y están confirmados en la "Carrera UTN FRC". |
| `organizador1` | Organizador | Crear circuitos, carreras, categorías y tandas; publicar carreras; cerrar el cronometraje. |
| `admin1` | Administrador | Revisar los tiempos dudosos y publicar los resultados. |
| `chip-cronometraje` (cliente, no usuario) | Chip | Enviar las lecturas del chip. Se pide el token con su secreto (`CHIP_CLIENT_SECRET` en `.env.example`). |

Cómo pedir un token (válido por 5 minutos), en PowerShell:
```powershell
$tokenUrl = 'http://localhost:8180/realms/carreras/protocol/openid-connect/token'
# Usuario (por ejemplo ciclista1):
(Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'password'; client_id = 'carreras-api'; username = 'ciclista1'; password = '<contraseña de .env.example>' }).access_token
# Chip:
(Invoke-RestMethod -Method Post -Uri $tokenUrl -Body @{ grant_type = 'client_credentials'; client_id = 'chip-cronometraje'; client_secret = '<secreto de .env.example>' }).access_token
```

## 7. Cómo probarlo

Los datos iniciales incluyen una **"Carrera UTN FRC"** (con fecha de hoy, largada a las 08:00) con los tres ciclistas ya confirmados, para poder probar el cronometraje en el momento.

El recorrido de la demo es:

1. Un visitante, sin token, lista las carreras publicadas.
2. `organizador1` crea un circuito (el sistema lo traza con OSRM y calcula la distancia), una carrera, una categoría y una tanda, y la publica.
3. `ciclista1` se inscribe: queda pendiente de pago, con categoría y dorsal.
4. `ciclista1` pide el cobro, abre el enlace de Mercado Pago y paga con el usuario comprador de prueba. Mercado Pago avisa por ngrok y la inscripción queda confirmada.
5. Se prueban los rechazos de seguridad: sin token (401), con un rol que no corresponde o datos de otro ciclista (403).
6. El chip envía las lecturas de tres ciclistas en la "Carrera UTN FRC": uno completa el recorrido, otro se saltea un checkpoint y el tercero abandona. `organizador1` cierra el cronometraje.
7. `admin1` intenta publicar (no puede: hay un tiempo en revisión), revisa el tiempo dudoso, lo valida y publica. Cualquiera consulta los resultados sin token.

Hay dos formas de recorrerlo:

- **Colección de Postman** (`docs/postman/`), con el mismo recorrido y un test en cada pedido:
  - En Postman: *Import* → elegir los dos archivos de `docs/postman/` → seleccionar el environment **local (gateway)** → clic derecho en la colección → *Run collection*.
  - Con Newman (necesita Node.js), desde la raíz del repositorio y con los datos iniciales recién cargados:
    ```bash
    npx newman run docs/postman/carreras-ciclismo.postman_collection.json -e docs/postman/local.postman_environment.json
    ```
    Tiene que terminar con 0 fallidas. El pago en el checkout de Mercado Pago se hace a mano: el enlace queda en la variable `linkPago`. Detalles en [`docs/08-pruebas.md`](docs/08-pruebas.md).
- **Comandos de PowerShell**, de a uno y con el resultado esperado de cada paso: [`docs/07-infraestructura.md`](docs/07-infraestructura.md), sección **"Demo completa por el gateway"**.

El cronometraje de la "Carrera UTN FRC" se puede hacer una sola vez (con la colección o con los comandos). Para repetir la demo desde el principio, volver al estado inicial (ver la sección 9).

## 8. Estructura del repositorio

| Carpeta o archivo | Contenido |
|---|---|
| `commons/` | Librería común a los microservicios: formato de los errores, excepciones y lectura de roles de Keycloak. |
| `api-gateway/` | Gateway: rutas y control de token y rol. |
| `ms-carreras/` | Microservicio de circuitos, carreras, categorías y tandas. |
| `ms-inscripciones/` | Microservicio de ciclistas e inscripciones. |
| `ms-pagos/` | Microservicio de pagos con Mercado Pago. |
| `ms-resultados/` | Microservicio de cronometraje, tiempos y resultados. |
| `keycloak/` | Configuración de Keycloak (roles, clientes y usuarios de prueba) que se importa al arrancar. |
| `docs/` | Documentación del proyecto y diagramas. |
| `defensa/` | Material de estudio del equipo para la defensa. |
| `docker-compose.yml` | Definición de todos los contenedores. |
| `build.sh` | Compila todo, corre los tests y construye las imágenes de Docker. |
| `.env.example` | Plantilla de configuración: se copia a `.env`. |

## 9. Problemas comunes

| Problema | Solución |
|---|---|
| `docker compose` da error de conexión (por ejemplo `cannot connect to the Docker daemon` o `pipe ... not found`). | Docker Desktop está cerrado. Abrirlo y esperar a que diga que está corriendo. |
| `./build.sh` no hace nada o da error en PowerShell. | Es un script de bash: correrlo desde **Git Bash** (clic derecho en la carpeta → "Open Git Bash here"). |
| Una llamada que andaba empieza a dar **401**. | El token venció: duran 5 minutos. Pedir uno nuevo. |
| Un contenedor queda `unhealthy` o se reinicia. | Ver qué pasó con `docker compose logs <nombre>` (por ejemplo `docker compose logs ms-pagos`). |
| Hay que volver a los datos iniciales (por ejemplo, para repetir la demo). | `docker compose down -v` y después `docker compose up -d --wait`. **Borra todos los datos** cargados y vuelve a crear las bases y los usuarios de prueba. |
| El pago no se confirma. | Revisar en http://localhost:4040 que haya llegado el aviso de Mercado Pago, y que `NGROK_DOMAIN` y `MP_ACCESS_TOKEN` estén bien en `.env`. |

## 10. Documentación

| Documento | Tema |
|---|---|
| [`docs/00-decisiones.md`](docs/00-decisiones.md) | Decisiones de diseño y sus motivos, y parámetros de negocio. |
| [`docs/01-vision-y-problema.md`](docs/01-vision-y-problema.md) | Visión y problema que resuelve. |
| [`docs/02-alcance-mvp.md`](docs/02-alcance-mvp.md) | Funcionalidades, reglas de negocio y proceso principal. |
| [`docs/03-arquitectura.md`](docs/03-arquitectura.md) | Arquitectura (C4) y comunicación entre servicios. |
| [`docs/04-endpoints.md`](docs/04-endpoints.md) | Endpoints de cada microservicio y quién puede usarlos. |
| [`docs/05-datos.md`](docs/05-datos.md) | Modelo de datos de cada base y datos iniciales. |
| [`docs/06-seguridad.md`](docs/06-seguridad.md) | Seguridad: Keycloak, roles y validación de tokens. |
| [`docs/07-infraestructura.md`](docs/07-infraestructura.md) | Versiones, configuración, arranque y comandos de prueba. |
| [`docs/08-pruebas.md`](docs/08-pruebas.md) | Escenarios de prueba. |
| [`docs/09-compromiso.md`](docs/09-compromiso.md) | Alcance comprometido con la cátedra. |

## Equipo

Desarrollado por Bartolomé de la Colina, Milagros Carrió y Bruno Astori, trabajando juntos en todas las partes. Este repositorio es una copia del original, alojado en GitLab.
