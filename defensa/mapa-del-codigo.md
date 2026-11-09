# Mapa del código

Completar a medida que se programa (Claude Code lo actualiza al terminar cada etapa). Sirve para responder rápido "mostrame dónde está X" en la defensa.

## Dónde está cada regla de negocio
| Regla | Microservicio | Clase y método | Test |
|---|---|---|---|
| RN01 Carrera publicada y cierre 24 h | ms-inscripciones | | |
| RN02 Perfil completo | ms-inscripciones | | |
| RN03 Sin inscripción duplicada | ms-inscripciones | | |
| RN04 Asignación de categoría | ms-inscripciones | | |
| RN05 Asignación de dorsal | ms-inscripciones | | |
| D22 Categorías sin superposición de edad | ms-carreras | (etapa 3) | (etapa 3) |
| RN06 Vencimiento 48 h | ms-inscripciones | | |
| RN07 Verificación del webhook e idempotencia | ms-pagos | | |
| RN08 Confirmación de la inscripción | ms-inscripciones | | |
| RN09 Cancelación y reembolso 72 h | ms-inscripciones | | |
| RN10 Trazado con OSRM | ms-carreras | | |
| RN11 Carrera de la lectura | ms-resultados | | |
| RN12 Punto de control más cercano | ms-resultados | | |
| RN13 Salida y llegada en el mismo punto | ms-resultados | | |
| RN14 Lecturas repetidas y fuera de orden | ms-resultados | | |
| RN15 Tiempo total | ms-resultados | | |
| RN16 Plausibilidad (velocidad, checkpoints) | ms-resultados | | |
| RN17 DNF y DNS | ms-resultados | | |
| RN18 Clasificación por categoría | ms-resultados | | |
| RN19 Publicación | ms-resultados | | |
| RN20 Acceso por rol y propiedad | gateway + todos | | |

## Dónde está cada endpoint
| Endpoint | Controller | Service |
|---|---|---|
| (completar) | | |

## Integraciones y transversales
| Tema | Dónde |
|---|---|
| Cliente OSRM | |
| Cliente Mercado Pago | |
| Webhook | |
| Reintentos del aviso de pago | |
| Rutas y Security Filter del gateway | |
| Configuración de seguridad de cada servicio | |
| commons: formato de error y excepciones | Formato: `commons/.../error/ErrorResponse`. Traducción a HTTP: `error/GlobalExceptionHandler` (test: `GlobalExceptionHandlerTest`). Excepciones base en `excepciones/`: `RecursoNoEncontradoException` 404, `ConflictoException` 409, `ReglaDeNegocioException` 422, `ServicioExternoException` 502, `ServicioNoDisponibleException` 503. Errores inesperados (500): `GlobalExceptionHandler.errorInesperado` |
| commons: 401 y 403 de los filtros | `commons/.../seguridad/SeguridadErrorHandler` (test: `SeguridadErrorHandlerTest`). Cómo engancharlo: comentario de la clase y `docs/06-seguridad.md` |
| commons: roles de Keycloak | `commons/.../seguridad/KeycloakRolesConverter` (`realm_access.roles` → `ROLE_*`; test: `KeycloakRolesConverterTest`). Nombres de los roles: `seguridad/Roles` |
| commons: registro automático en cada servicio | `commons/.../CommonsAutoConfiguration` y `commons/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (test: `CommonsAutoConfigurationTest`) |
| Datos iniciales (SQL) | |
| realm de Keycloak | `keycloak/realm-export.json`: roles, clientes, usuarios de prueba y duración del token (5 min). Los secretos se toman de `.env` con `${...}` |
| Contenedores, red y volúmenes | `docker-compose.yml` |
| Variables de entorno | `.env.example` (plantilla); `.env` no se versiona |
| Comandos para verificar Keycloak | `docs/07-infraestructura.md`, sección "Verificación de Keycloak" |
