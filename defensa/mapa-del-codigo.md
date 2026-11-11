# Mapa del código

Completar a medida que se programa (Claude Code lo actualiza al terminar cada etapa). Sirve para responder rápido "mostrame dónde está X" en la defensa.

## Dónde está cada regla de negocio
Rutas abreviadas: `service/...` en ms-carreras es `ms-carreras/src/main/java/ar/edu/utnfc/backend/carreras/service/...`.

| Regla | Microservicio | Clase y método | Test |
|---|---|---|---|
| RN01 Carrera publicada y cierre 24 h | ms-inscripciones | | |
| RN02 Perfil completo | ms-inscripciones | | |
| RN03 Sin inscripción duplicada | ms-inscripciones | | |
| RN04 Asignación de categoría | ms-inscripciones | | |
| RN05 Asignación de dorsal | ms-inscripciones | | |
| D22 Categorías sin superposición de edad | ms-carreras | `service/CategoriaService.validarSinSuperposicion` (comparación de rangos: `entity/Categoria.seSuperponeCon`) | `CategoriaServiceTest` |
| RN06 Vencimiento 48 h | ms-inscripciones | | |
| RN07 Verificación del webhook e idempotencia | ms-pagos | | |
| RN08 Confirmación de la inscripción | ms-inscripciones | | |
| RN09 Cancelación y reembolso 72 h | ms-inscripciones | | |
| RN10 Trazado con OSRM | ms-carreras | `service/CircuitoService.crear` / `modificar` (salida y llegada obligatorias: `validarPuntos`; tipos por orden: `aplicarTrazado`). Llamada a OSRM y 502: `cliente/OsrmClient.trazar` | `CircuitoServiceTest`, `OsrmClientTest` |
| F03 Condiciones para publicar (categorías, tandas, todas con tanda) | ms-carreras | `service/CarreraService.publicar`; carrera publicada no se modifica: `CarreraService.buscarBorrador` | `CarreraServiceTest` |
| RN11 Carrera de la lectura | ms-resultados | | |
| RN12 Punto de control más cercano | ms-resultados | | |
| RN13 Salida y llegada en el mismo punto | ms-resultados | | |
| RN14 Lecturas repetidas y fuera de orden | ms-resultados | | |
| RN15 Tiempo total | ms-resultados | | |
| RN16 Plausibilidad (velocidad, checkpoints) | ms-resultados | | |
| RN17 DNF y DNS | ms-resultados | | |
| RN18 Clasificación por categoría | ms-resultados | | |
| RN19 Publicación | ms-resultados | | |
| RN20 Acceso por rol y propiedad | gateway + todos | ms-carreras: `config/SeguridadConfig` (roles por endpoint, todos juntos) | Probado a mano: `docs/07`, "Verificación de ms-carreras" |

## Dónde está cada endpoint
| Endpoint | Controller | Service |
|---|---|---|
| POST/GET `/api/circuitos`, GET/PUT `/api/circuitos/{id}` | ms-carreras `controller/CircuitoController` | `service/CircuitoService` |
| POST/GET `/api/carreras`, GET/PUT `/api/carreras/{id}`, PATCH `/api/carreras/{id}/publicacion` | ms-carreras `controller/CarreraController` | `service/CarreraService` |
| POST/GET `/api/carreras/{id}/categorias`, PUT/DELETE `.../categorias/{idCategoria}` | ms-carreras `controller/CategoriaController` | `service/CategoriaService` |
| POST/GET `/api/carreras/{id}/tandas`, PUT `.../tandas/{idTanda}` | ms-carreras `controller/TandaController` | `service/TandaService` |
| F20 (cambios pendientes, aprobación, rechazo) | no implementado (prioridad Baja) | — |

## Integraciones y transversales
| Tema | Dónde |
|---|---|
| Cliente OSRM | `ms-carreras/.../cliente/OsrmClient` (coordenadas lon,lat; distancia en metros; punto a más de 100 m de una calle = sin ruta). URL y timeout: `config/OsrmConfig` y `osrm.*` en `application.yml` |
| Cliente Mercado Pago | |
| Webhook | |
| Reintentos del aviso de pago | |
| Rutas y Security Filter del gateway | |
| Configuración de seguridad de cada servicio | ms-carreras: `config/SeguridadConfig` (usa `SeguridadErrorHandler` de commons). Issuer y claves de Keycloak: `application.yml` / `application-docker.yml` |
| commons: formato de error y excepciones | Formato: `commons/.../error/ErrorResponse`. Traducción a HTTP: `error/GlobalExceptionHandler` (test: `GlobalExceptionHandlerTest`). Excepciones base en `excepciones/`: `RecursoNoEncontradoException` 404, `ConflictoException` 409, `ReglaDeNegocioException` 422, `ServicioExternoException` 502, `ServicioNoDisponibleException` 503. Errores inesperados (500): `GlobalExceptionHandler.errorInesperado` |
| commons: 401 y 403 de los filtros | `commons/.../seguridad/SeguridadErrorHandler` (test: `SeguridadErrorHandlerTest`). Cómo engancharlo: comentario de la clase y `docs/06-seguridad.md` |
| commons: roles de Keycloak | `commons/.../seguridad/KeycloakRolesConverter` (`realm_access.roles` → `ROLE_*`; test: `KeycloakRolesConverterTest`). Nombres de los roles: `seguridad/Roles` |
| commons: registro automático en cada servicio | `commons/.../CommonsAutoConfiguration` y `commons/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (test: `CommonsAutoConfigurationTest`) |
| Datos iniciales (SQL) | ms-carreras: `src/main/resources/data.sql` (circuito, 3 carreras, tandas y categorías D21; ids en `docs/05-datos.md`) |
| Swagger de cada servicio | ms-carreras: `config/OpenApiConfig`, en `http://localhost:8081/swagger-ui.html` |
| Imagen y healthcheck de cada servicio | `ms-carreras/Dockerfile` (solo copia el JAR); servicio y healthcheck en `docker-compose.yml`; compilación en `build.sh` |
| realm de Keycloak | `keycloak/realm-export.json`: roles, clientes, usuarios de prueba y duración del token (5 min). Los secretos se toman de `.env` con `${...}` |
| Contenedores, red y volúmenes | `docker-compose.yml` |
| Variables de entorno | `.env.example` (plantilla); `.env` no se versiona |
| Comandos para verificar Keycloak | `docs/07-infraestructura.md`, sección "Verificación de Keycloak" |
| Comandos para verificar ms-carreras | `docs/07-infraestructura.md`, sección "Verificación de ms-carreras" |
