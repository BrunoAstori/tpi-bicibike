# Mapa del código

Completar a medida que se programa (Claude Code lo actualiza al terminar cada etapa). Sirve para responder rápido "mostrame dónde está X" en la defensa.

## Dónde está cada regla de negocio
Rutas abreviadas (ms-pagos: `ms-pagos/src/main/java/ar/edu/utnfc/backend/pagos/...`; ms-resultados: `ms-resultados/src/main/java/ar/edu/utnfc/backend/resultados/...`, tests en `LecturaServiceTest`, `TiempoServiceTest` y `ClasificacionServiceTest`): `service/...` en ms-carreras es `ms-carreras/src/main/java/ar/edu/utnfc/backend/carreras/service/...`; en ms-inscripciones, `ms-inscripciones/src/main/java/ar/edu/utnfc/backend/inscripciones/service/...`. Los tests de ms-inscripciones están en `InscripcionServiceTest` (con ms-carreras simulado, cada test empieza con el número de regla) y `EstadoInscripcionTest`.

| Regla | Microservicio | Clase y método | Test |
|---|---|---|---|
| RN01 Carrera publicada y cierre 24 h | ms-inscripciones | `service/InscripcionService.inscribir` (largada = fecha + hora de la tanda de la categoría: método `largada`) | `rn01...` |
| RN02 Perfil completo | ms-inscripciones | `service/InscripcionService.inscribir`; condición en `entity/Ciclista.perfilCompleto` | `rn02...` |
| RN03 Sin inscripción duplicada | ms-inscripciones | `service/InscripcionService.inscribir` (`InscripcionRepository.existsBy...EstadoIn` con `EstadoInscripcion.ACTIVOS`); respaldo en la base: índice único parcial en `data.sql`; si dos inscripciones simultáneas chocan contra el índice, `inscribir` captura `DataIntegrityViolationException` del `saveAndFlush` y responde 409 | `rn03...`, `inscripcionSimultanea...` |
| RN04 Asignación de categoría | ms-inscripciones | `service/InscripcionService.inscribir`; edad: `entity/Ciclista.edadAl(fechaCorte)`, con la fecha de corte de `inscripciones.edad-corte` en `application.yml` (`"12-31"` = 31/12 del año de la carrera); rango y género: `cliente/CarrerasClient.Categoria.corresponde` | `rn04...`, `CarrerasClientTest` |
| RN05 Asignación de dorsal | ms-inscripciones | `service/InscripcionService.siguienteDorsalLibre` (`InscripcionRepository.findDorsales`); respaldo: índice único parcial en `data.sql` (choque simultáneo → 409, igual que RN03) | `rn05...`, `inscripcionSimultanea...` |
| D22 Categorías sin superposición de edad | ms-carreras | `service/CategoriaService.validarSinSuperposicion` (comparación de rangos: `entity/Categoria.seSuperponeCon`) | `CategoriaServiceTest` |
| RN06 Vencimiento 48 h | ms-inscripciones | Plazo: `InscripcionService.inscribir` (`venceEn` = 48 h o cierre de inscripciones, lo que llegue antes). Tarea programada: `InscripcionService.vencerImpagas` (`@Scheduled`, cada minuto; `@EnableScheduling` en `MsInscripcionesApplication`). El dorsal se libera porque VENCIDA no es un estado activo | `rn06...` |
| RN07 Verificación del webhook e idempotencia | ms-pagos | `service/PagoService.procesarWebhook`: solo toma tipo e id de la URL y consulta el pago a Mercado Pago (`cliente/MercadoPagoClient.consultarPago`); un pago ya APROBADO no cambia (idempotente); pago desconocido → se ignora y se registra en el log. El controller (`controller/PagoController.webhook`) responde siempre 200 | `PagoServiceTest` (`rn07...`) |
| RN08 Confirmación de la inscripción | ms-inscripciones + ms-pagos | ms-inscripciones: `InscripcionService.confirmar` → `entity/Inscripcion.confirmar` → `EstadoInscripcion.confirmar` (CONFIRMADA → CONFIRMADA: idempotente; VENCIDA/CANCELADA → 409). ms-pagos: `PagoService.avisarAprobado` (409 → `Pago.marcarParaReembolso`) | `rn08...`, `EstadoInscripcionTest`; ms-pagos `PagoServiceTest.rn08...` |
| RN09 Cancelación y reembolso 72 h | ms-inscripciones | `InscripcionService.cancelar` (409 si ya largó; anticipación de 72 h); `entity/Inscripcion.cancelar` (reembolso solo si `estado.pagada()`). Se registra `conReembolso` pero todavía no se pide a ms-pagos (etapa 5, F10) | `rn09...` |
| RN10 Trazado con OSRM | ms-carreras | `service/CircuitoService.crear` / `modificar` (salida y llegada obligatorias: `validarPuntos`; tipos por orden: `aplicarTrazado`). Llamada a OSRM y 502: `cliente/OsrmClient.trazar` | `CircuitoServiceTest`, `OsrmClientTest` |
| F06 Cobro con Mercado Pago | ms-pagos | `service/PagoService.crear`: consulta la inscripción con el token del ciclista (propiedad y PENDIENTE_PAGO), reusa un cobro pendiente, crea la preferencia (`cliente/MercadoPagoClient.crearPreferencia`; falla → 502, no se guarda nada) | `PagoServiceTest` (`f06...`) |
| F03 Condiciones para publicar (categorías, tandas, todas con tanda) | ms-carreras | `service/CarreraService.publicar`; carrera publicada no se modifica: `CarreraService.buscarBorrador` | `CarreraServiceTest` |
| RN11 Carrera de la lectura | ms-resultados | `ms-resultados/.../service/LecturaService.participanteDelDia`: busca al ciclista en los padrones copiados de carreras de esa fecha; si no está, pregunta a ms-inscripciones (`GET /api/inscripciones/confirmada`) y abre ese cronometraje (`abrirCronometraje`: copia circuito, puntos y padrón). 0 → 422, más de una → 409 | `rn11...` |
| RN12 Punto de control más cercano | ms-resultados | `ms-resultados/.../service/LecturaService.registrar` (el más cercano dentro de `resultados.radio-metros`); distancia: `entity/PuntoControlCopia.distanciaMetros` (haversine) | `rn12...` |
| RN13 Salida y llegada en el mismo punto | ms-resultados | `ms-resultados/.../service/LecturaService.registrar` (si ya tiene salida y algún checkpoint, la lectura en ese lugar es la llegada); `PuntoControlCopia.mismoLugarQue` | `rn13...` |
| RN14 Lecturas repetidas y fuera de orden | ms-resultados | `ms-resultados/.../service/LecturaService.registrar`: repetida (mismo punto) → 200 y se ignora; respaldo: UK (participante, punto_orden) en `entity/Lectura`. Fuera de orden: el orden de los puntos no coincide con el de las horas → se guarda con `fueraDeOrden` y el tiempo va a revisión | `rn14...` |
| RN15 Tiempo total | ms-resultados | `ms-resultados/.../service/LecturaService.calcularTiempo` (sin salida → hora de la tanda y EN_REVISION) → `entity/Tiempo.registrarLlegada` (llegada − salida) | `rn15...` |
| RN16 Plausibilidad (velocidad, checkpoints) | ms-resultados | Checkpoints faltantes: `ms-resultados/.../service/LecturaService.calcularTiempo`. Velocidad fuera de 5–60 km/h (`resultados.velocidad-*` en `application.yml`): `entity/Tiempo.registrarLlegada` | `rn16...` |
| RN17 DNF y DNS | ms-resultados | `ms-resultados/.../service/TiempoService.cerrar` (manual, 409 antes de la largada) y `cerrarVencidos` (`@Scheduled` cada minuto, al pasar el tiempo límite). EN_CARRERA → DNF; sin tiempo → DNS | `TiempoServiceTest.rn17...` |
| RN18 Clasificación por categoría | ms-resultados | `ms-resultados/.../service/ClasificacionService.clasificar` (estático: por categoría, validados por tiempo, empate = misma posición, diferencias, después sin resolver y DNF/DESCARTADO, sin DNS) | `ClasificacionServiceTest.rn18...` |
| RN19 Publicación | ms-resultados | `ms-resultados/.../service/ClasificacionService.publicar` (cronometraje CERRADO: `entity/Cronometraje.verificarCerrado`; sin EN_REVISION; guarda `entity/ResultadoPublicado` y pasa a PUBLICADO, que ya no acepta cambios) | `ClasificacionServiceTest.rn19...` |
| F15 / D14 Revisión del administrador | ms-resultados | `ms-resultados/.../service/TiempoService.validar` / `corregir` / `descartar` (solo con el cronometraje cerrado) → `entity/Tiempo.validar` / `corregir` / `descartar` (solo si está EN_REVISION, si no 409) | `TiempoServiceTest.f15...` |
| D19 Patrón State (estados de la inscripción) | ms-inscripciones | `entity/EstadoInscripcion` (cada estado redefine `confirmar`, `vencer`, `cancelar`; lo demás lanza 409). La entidad `Inscripcion` delega y el service no compara estados | `EstadoInscripcionTest` |
| RN20 Acceso por rol y propiedad | gateway + todos | Roles por endpoint: `config/SeguridadConfig` de cada servicio. Propiedad en ms-inscripciones: `InscripcionService.buscarVisible` (sub del token = dueño, si no 403); el perfil siempre se busca por el sub (`CiclistaService`) | `rn20...`; a mano: `docs/07`, "Verificación de ms-carreras" y "de ms-inscripciones" |

## Dónde está cada endpoint
| Endpoint | Controller | Service |
|---|---|---|
| POST/GET `/api/circuitos`, GET/PUT `/api/circuitos/{id}` | ms-carreras `controller/CircuitoController` | `service/CircuitoService` |
| POST/GET `/api/carreras`, GET/PUT `/api/carreras/{id}`, PATCH `/api/carreras/{id}/publicacion` | ms-carreras `controller/CarreraController` | `service/CarreraService` |
| POST/GET `/api/carreras/{id}/categorias`, PUT/DELETE `.../categorias/{idCategoria}` | ms-carreras `controller/CategoriaController` | `service/CategoriaService` |
| POST/GET `/api/carreras/{id}/tandas`, PUT `.../tandas/{idTanda}` | ms-carreras `controller/TandaController` | `service/TandaService` |
| F20 (cambios pendientes, aprobación, rechazo) | no implementado (prioridad Baja) | — |
| POST `/api/ciclistas`, GET/PUT `/api/ciclistas/me`, GET `/api/ciclistas`, GET `/api/ciclistas/{id}` | ms-inscripciones `controller/CiclistaController` | `service/CiclistaService` |
| POST/GET `/api/inscripciones`, GET `/api/inscripciones/mias`, GET `/api/inscripciones/{id}`, PATCH `.../{id}/cancelacion`, PATCH `.../{id}/confirmacion` (interno, rol SERVICIO) | ms-inscripciones `controller/InscripcionController` | `service/InscripcionService` |
| POST `/api/pagos` (Ciclista), GET `/api/pagos/{id}` (Ciclista propio, Admin), POST `/api/pagos/webhook` (público) | ms-pagos `controller/PagoController` | `service/PagoService` |
| GET `/api/inscripciones/padron`, GET `/api/inscripciones/confirmada` (internos, rol SERVICIO, para ms-resultados) | ms-inscripciones `controller/InscripcionController` (DTO `dto/ParticipanteResponse`) | `service/InscripcionService.padron` / `confirmadas` |
| POST `/api/lecturas` (Chip) | ms-resultados `controller/LecturaController` | `service/LecturaService` |
| GET `/api/resultados/carreras/{id}/tiempos`, GET `/api/resultados/tiempos/{id}`, PATCH `.../carreras/{id}/cierre`, PATCH `.../tiempos/{id}/validacion`, `/correccion`, `/descarte` | ms-resultados `controller/TiempoController` | `service/TiempoService` |
| GET `/api/resultados/carreras/{id}/preliminar`, PATCH `.../publicacion`, GET `/api/resultados/carreras/{id}` y `.../categorias/{idCategoria}` (públicos) | ms-resultados `controller/ClasificacionController` | `service/ClasificacionService` |
| No implementados: GET `/api/lecturas`, GET `/api/resultados/mios`, GET `/api/pagos?...` | — (ver `docs/04-endpoints.md`) | — |

## Integraciones y transversales
| Tema | Dónde |
|---|---|
| Cliente OSRM | `ms-carreras/.../cliente/OsrmClient` (coordenadas lon,lat; distancia en metros; punto a más de 100 m de una calle = sin ruta). URL y timeout: `config/OsrmConfig` y `osrm.*` en `application.yml` |
| Cliente de ms-carreras (desde ms-inscripciones) | `ms-inscripciones/.../cliente/CarrerasClient`: carrera, categorías y tandas por los GET públicos; 404 si la carrera no existe; timeout o error → `ServicioNoDisponibleException` (503). URL y timeout: `config/CarrerasClientConfig` y `ms-carreras.*` en `application.yml` (test: `CarrerasClientTest`) |
| Cliente Mercado Pago | `ms-pagos/.../cliente/MercadoPagoClient` (POST `/checkout/preferences` con `external_reference` = id de inscripción, `notification_url` = `https://${NGROK_DOMAIN}/api/pagos/webhook`; GET `/v1/payments/{id}`). Access token por header fijo en `config/ClientesConfig` (solo desde `MP_ACCESS_TOKEN`) |
| Clientes de ms-resultados | `ms-resultados/.../cliente/CarrerasClient` (carrera pública; circuito con token de servicio), `cliente/InscripcionesClient` (padrón y confirmadas), `cliente/TokenServicioClient` (client credentials de `ms-resultados`). Timeout 3 s → 503: `config/ClientesConfig` |
| Webhook | `ms-pagos/.../controller/PagoController.webhook` (acepta `?type=payment&data.id=` y el formato viejo `?topic=&id=`) → `PagoService.procesarWebhook`. Público en `config/SeguridadConfig`. Llega por ngrok (servicio `ngrok` en `docker-compose.yml`, inspector en `localhost:4040`) |
| Reintentos del aviso de pago | `ms-pagos/.../service/PagoService.reintentarAvisos` (`@Scheduled` cada 30 s, `pagos.aviso-frecuencia`): reenvía los pagos con `avisoPendiente`. Token de servicio (client credentials de `ms-pagos`, rol SERVICIO): `cliente/InscripcionesClient.tokenDeServicio` |
| Rutas y Security Filter del gateway | |
| Configuración de seguridad de cada servicio | `config/SeguridadConfig` de ms-carreras, ms-inscripciones, ms-pagos y ms-resultados (usan `SeguridadErrorHandler` de commons). Issuer y claves de Keycloak: `application.yml` / `application-docker.yml` |
| commons: formato de error y excepciones | Formato: `commons/.../error/ErrorResponse`. Traducción a HTTP: `error/GlobalExceptionHandler` (test: `GlobalExceptionHandlerTest`). Excepciones base en `excepciones/`: `RecursoNoEncontradoException` 404, `ConflictoException` 409, `ReglaDeNegocioException` 422, `ServicioExternoException` 502, `ServicioNoDisponibleException` 503. Errores inesperados (500): `GlobalExceptionHandler.errorInesperado` |
| commons: 401 y 403 de los filtros | `commons/.../seguridad/SeguridadErrorHandler` (test: `SeguridadErrorHandlerTest`). Cómo engancharlo: comentario de la clase y `docs/06-seguridad.md` |
| commons: roles de Keycloak | `commons/.../seguridad/KeycloakRolesConverter` (`realm_access.roles` → `ROLE_*`; test: `KeycloakRolesConverterTest`). Nombres de los roles: `seguridad/Roles` |
| commons: registro automático en cada servicio | `commons/.../CommonsAutoConfiguration` y `commons/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (test: `CommonsAutoConfigurationTest`) |
| Datos iniciales (SQL) | ms-carreras: `src/main/resources/data.sql` (circuito, 3 carreras, tandas y categorías D21). ms-inscripciones: `src/main/resources/data.sql` (índices únicos parciales, ciclista1–3, inscripciones 1–5). ms-resultados: `src/main/resources/data.sql` (cronometraje abierto de la "Carrera de hoy", puntos y padrón copiados). Ids en `docs/05-datos.md` |
| Parámetros de negocio | ms-inscripciones: `inscripciones.*` (24 h, 48 h, 72 h); ms-resultados: `resultados.*` (50 m, 5–60 km/h); en `application.yml`, tomados de las variables de `.env` |
| Swagger de cada servicio | `config/OpenApiConfig`: ms-carreras en `http://localhost:8081/swagger-ui.html`, ms-inscripciones en `:8082`, ms-pagos en `:8083`, ms-resultados en `:8084` (hasta la etapa 7) |
| Imagen y healthcheck de cada servicio | `Dockerfile` de cada servicio (solo copian el JAR); servicio y healthcheck en `docker-compose.yml`; compilación en `build.sh` |
| realm de Keycloak | `keycloak/realm-export.json`: roles, clientes, usuarios de prueba (con id fijo = `sub` del token, lo usan los `data.sql`) y duración del token (5 min). Los secretos se toman de `.env` con `${...}` |
| Contenedores, red y volúmenes | `docker-compose.yml` |
| Variables de entorno | `.env.example` (plantilla); `.env` no se versiona |
| Comandos para verificar Keycloak | `docs/07-infraestructura.md`, sección "Verificación de Keycloak" |
| Comandos para verificar ms-carreras | `docs/07-infraestructura.md`, sección "Verificación de ms-carreras" |
| Comandos para verificar ms-inscripciones | `docs/07-infraestructura.md`, sección "Verificación de ms-inscripciones" (bash y PowerShell) |
