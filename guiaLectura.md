# Lista de lectura para la defensa

Orden recomendado: de lo general a lo particular. Para cada cosa: dónde está y qué tenés que poder explicar.
Índice maestro del código: `defensa/mapa-del-codigo.md` (repo). Si no encontrás una clase, buscala ahí o con Ctrl+P en VS Code.
Paquete base de todos los servicios: `ar.edu.utnfc.backend.<servicio>` dentro de `src/main/java`.

## 1. El panorama (qué hace el sistema y por qué así)
| Qué leer | Dónde | Qué tenés que poder explicar |
|---|---|---|
| Problema y visión | repo `docs/01-vision-y-problema.md` | Qué problema resuelve el sistema, en 1 minuto |
| Alcance, reglas y proceso | repo `docs/02-alcance-mvp.md` (proyecto: `claude/alcance-mvp.md`) | F01–F20, RN01–RN20, estados de inscripción/pago/tiempo/carrera, proceso P1–P15 |
| Decisiones | repo `docs/00-decisiones.md` (proyecto: `claude/decisiones-tpi.md`) | El porqué de D01–D23; las más preguntables: D04, D06, D07, D08, D10, D11, D14, D18, D19 |
| Arquitectura | repo `docs/03-arquitectura.md` + diagramas C1/C2 en `docs/diagramas/` | Los 4 microservicios + gateway, quién llama a quién, qué pasa si uno se cae (503) |
| Compromiso con la cátedra | repo `docs/09-compromiso.md` | Qué prometieron: es lo que se corrige |

## 2. Infraestructura (levantar todo)
| Qué leer | Dónde | Qué tenés que poder explicar |
|---|---|---|
| Compose | repo `docker-compose.yml` | Servicios, red interna, volúmenes, healthchecks, `depends_on` con `service_healthy`, qué puertos se publican |
| Variables | repo `.env.example` | Qué va en `.env` y por qué no se versiona |
| Build | repo `build.sh` + un `Dockerfile` (ej. `ms-carreras/Dockerfile`) | commons a `.m2`, `mvn package` → JAR, imagen que solo copia el JAR |
| Keycloak | repo `keycloak/realm-export.json` | Realm, roles, clientes (público vs confidencial), usuarios de prueba |
| Arranque y pruebas | repo `docs/07-infraestructura.md` | Comandos para levantar y probar |
| Preguntas de esta parte | proyecto `contexto/defensa/preguntas-para-repasar.md` | Las 14 preguntas de Docker y Keycloak/JWT |

## 3. commons (librería común)
Carpeta: `commons/src/main/java/ar/edu/utnfc/backend/commons/...`
| Clase | Qué explicar |
|---|---|
| `ErrorResponse` (record) | Formato de error único en todos los servicios |
| Excepciones: `RecursoNoEncontradoException` (404), `ConflictoException` (409), `ReglaDeNegocioException` (422), `ServicioNoDisponibleException` (503), `ServicioExternoException` (502) | Cada una con su código HTTP; el dominio lanza estas |
| `@RestControllerAdvice` (manejador global) | Convierte excepciones en `ErrorResponse`; el handler genérico 500 no expone el stack trace |
| `AuthenticationEntryPoint` y `AccessDeniedHandler` | Por qué 401/403 no pasan por el advice y cómo se arregló (D20) |
| `KeycloakRolesConverter` | Lee `realm_access.roles` del JWT y los convierte a `ROLE_*` |
| Autoconfiguración (archivo en `src/main/resources/META-INF/spring/`) | Cómo los servicios toman commons sin configurar nada |
| `commons/pom.xml` | Por qué las dependencias de Spring van `provided` |

## 4. Seguridad
| Qué leer | Dónde | Qué explicar |
|---|---|---|
| Diseño | repo `docs/06-seguridad.md` | Roles, 401 vs 403, dos niveles (gateway + servicio), propiedad del recurso |
| Config de cada servicio | `<servicio>/.../config/SeguridadConfig.java` | Resource server JWT, rutas públicas, rol por endpoint |
| Gateway (cuando esté, etapa 7) | `api-gateway/` | Rutas, validación del JWT, rutas públicas (carreras, resultados, webhook) |

## 5. ms-carreras
Carpeta: `ms-carreras/src/main/java/ar/edu/utnfc/backend/carreras/`
| Qué | Dónde | Qué explicar |
|---|---|---|
| Endpoints | `controller/` | Circuitos, carreras, categorías, tandas; cuáles son públicos |
| Reglas | `service/` (buscá `// RN10` y D22) | Circuito con salida y llegada; categorías superpuestas → 422 |
| Cliente OSRM | `cliente/` | Orden lon,lat, distancia en metros, timeout, 502 si falla |
| Entidades | `entity/` | Circuito–puntos de control, carrera–categorías–tandas |
| Datos iniciales | `src/main/resources/data.sql` | "Carrera UTN FRC" (carrera de hoy, D18) y carrera futura, categorías D21 |

## 6. ms-inscripciones (lo más preguntable)
Carpeta: `ms-inscripciones/src/main/java/ar/edu/utnfc/backend/inscripciones/`
| Qué | Dónde | Qué explicar |
|---|---|---|
| **Patrón State** | `entity/EstadoInscripcion.java` | Cada estado sabe qué transiciones admite; confirmar/vencer/cancelar; por qué enum (D19) |
| Entidad | `entity/Inscripcion.java` | Cómo delega en el estado (`this.estado = this.estado.confirmar(this)`) |
| **Reglas** | `service/InscripcionService.java` | RN01–RN05 al inscribir, RN06 vencimiento, RN08 confirmación idempotente, RN09 cancelación y reembolso, 409 por concurrencia |
| Perfil | `entity/Ciclista.java` | `edadAl(fechaCorte)` → RN04 configurable |
| Cliente de ms-carreras | `cliente/CarrerasClient.java` | RestClient, timeout, 503 si no responde |
| Tarea programada | buscá `@Scheduled` | Vence inscripciones impagas cada minuto |
| Config | `src/main/resources/application.yml` | Parámetros de negocio (48 h, 72 h, edad-corte) |
| Datos iniciales | `src/main/resources/data.sql` | Índices únicos parciales (solo activos), inscripciones del seed |
| Tests | `src/test/java/...` | Transiciones válidas e inválidas del enum, reglas |

## 7. ms-pagos (etapa 5, cuando esté)
| Qué | Dónde | Qué explicar |
|---|---|---|
| Cliente Mercado Pago | `ms-pagos/.../cliente/` | Preferencia (`init_point`, `external_reference`, `notification_url`) y consulta del pago |
| Webhook | `controller/` + `service/` | Por qué no se confía en el aviso (RN07), idempotencia, aviso a ms-inscripciones con reintentos (RN08) |
| ngrok | `docker-compose.yml` | Por qué hace falta una URL pública; inspector en localhost:4040 |

## 8. ms-resultados (etapa 6, cuando esté)
| Qué | Dónde | Qué explicar |
|---|---|---|
| Lecturas del chip | `ms-resultados/.../service/` | RN11 carrera inferida, RN12 punto más cercano (50 m), RN13 salida/llegada, RN14 repetidas |
| Tiempos | service | RN15 cálculo, RN16 EN_REVISION, RN17 DNF/DNS |
| Revisión y clasificación | service | F15 validar/corregir/descartar, RN18 orden y diferencias, RN19 publicación |
| Copia del padrón y circuito | service | Por qué copia datos (D10): el día de la carrera no depende de otros servicios |

## 9. Para la demo
| Qué | Dónde |
|---|---|
| Guion de la demo | repo `defensa/guion-demo.md` (proyecto: `contexto/defensa/guion-demo.md`) |
| Guía de preguntas y respuestas | repo `defensa/guia-de-estudio.md` (proyecto: `contexto/defensa/guia-de-estudio.md`) |
| Comandos de prueba | repo `docs/07-infraestructura.md` y `docs/08-pruebas.md` |
| Colección de Postman (etapa 8) | repo `docs/postman/` |

## 10. Apuntes de la cátedra que más se usan
Proyecto, carpeta `apuntes/`: 14 (Diseño de APIs), 15–17 (Spring), 16 (Spring Data), 18 (ApiClient), 19 (Gateway), 21 (Docker y Spring Security), 22 (Despliegue Docker). El 03 (Maven) para JAR y dependencias.