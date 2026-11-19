# Endpoints comprometidos

Todas las rutas se exponen a través del API Gateway (`http://localhost:8080`).

Seguridad: **Público** = sin token. **Ciclista / Organizador / Administrador / Chip** = rol requerido en el JWT. **Ciclista (propio)** = solo sobre sus datos (se compara el `sub` del token con el dueño). **Servicio interno** = llamada entre microservicios con token de servicio (rol SERVICIO).

Operaciones sin endpoint: el vencimiento de inscripciones a las 48 h es una tarea programada de ms-inscripciones; el cierre automático del cronometraje al vencer el tiempo límite lo ejecuta ms-resultados (existe además el cierre manual para probar con Postman).

## ms-carreras
| Microservicio | Recurso | Método HTTP | Endpoint | Operación de negocio | Seguridad |
|---|---|---|---|---|---|
| ms-carreras | Circuitos | POST | /api/circuitos | Crear un circuito trazándolo con OSRM y obtener su distancia y puntos de control | Organizador |
| ms-carreras | Circuitos | GET | /api/circuitos | Listar los circuitos disponibles | Organizador, Administrador |
| ms-carreras | Circuitos | GET | /api/circuitos/{id} | Consultar el trazado, la distancia y los puntos de control de un circuito | Organizador, Administrador, Servicio interno |
| ms-carreras | Circuitos | PUT | /api/circuitos/{id} | Modificar los puntos de un circuito y volver a trazarlo (si no tiene carreras publicadas) | Organizador |
| ms-carreras | Carreras | POST | /api/carreras | Registrar una carrera en borrador | Organizador |
| ms-carreras | Carreras | GET | /api/carreras | Listar las carreras publicadas, con filtro por fecha | Público |
| ms-carreras | Carreras | GET | /api/carreras/{id} | Consultar el detalle de una carrera (fecha, circuito, precio, tiempo límite) | Público |
| ms-carreras | Carreras | PUT | /api/carreras/{id} | Modificar los datos de una carrera en borrador. Si está publicada responde 409: la aprobación de cambios (F20) **no está implementada (prioridad Baja)** | Organizador |
| ms-carreras | Carreras | PATCH | /api/carreras/{id}/publicacion | Publicar una carrera y abrir las inscripciones | Organizador |
| ms-carreras | Cambios de carrera | GET | /api/carreras/cambios-pendientes | Listar los cambios de carreras pendientes de aprobación — **no implementado (prioridad Baja)** (F20) | Administrador |
| ms-carreras | Cambios de carrera | PATCH | /api/carreras/{id}/cambios/{idCambio}/aprobacion | Aprobar un cambio de una carrera publicada — **no implementado (prioridad Baja)** (F20) | Administrador |
| ms-carreras | Cambios de carrera | PATCH | /api/carreras/{id}/cambios/{idCambio}/rechazo | Rechazar un cambio de una carrera publicada — **no implementado (prioridad Baja)** (F20) | Administrador |
| ms-carreras | Categorías | POST | /api/carreras/{id}/categorias | Agregar una categoría con rango de edad, género y rango de dorsales (422 si el rango de edad se superpone con otra categoría del mismo género en la carrera, D22) | Organizador |
| ms-carreras | Categorías | GET | /api/carreras/{id}/categorias | Consultar las categorías de una carrera | Público |
| ms-carreras | Categorías | PUT | /api/carreras/{id}/categorias/{idCategoria} | Modificar una categoría de una carrera en borrador | Organizador |
| ms-carreras | Categorías | DELETE | /api/carreras/{id}/categorias/{idCategoria} | Quitar una categoría de una carrera en borrador | Organizador |
| ms-carreras | Tandas | POST | /api/carreras/{id}/tandas | Agregar una tanda de largada con su hora y categorías | Organizador |
| ms-carreras | Tandas | GET | /api/carreras/{id}/tandas | Consultar las tandas y horarios de largada | Público |
| ms-carreras | Tandas | PUT | /api/carreras/{id}/tandas/{idTanda} | Modificar el horario o las categorías de una tanda | Organizador |

## ms-inscripciones
| Microservicio | Recurso | Método HTTP | Endpoint | Operación de negocio | Seguridad |
|---|---|---|---|---|---|
| ms-inscripciones | Ciclistas | POST | /api/ciclistas | Completar el perfil del ciclista autenticado (documento, fecha de nacimiento, género) | Ciclista |
| ms-inscripciones | Ciclistas | GET | /api/ciclistas/me | Consultar el perfil propio | Ciclista |
| ms-inscripciones | Ciclistas | PUT | /api/ciclistas/me | Actualizar los datos del perfil propio | Ciclista |
| ms-inscripciones | Ciclistas | GET | /api/ciclistas | Listar los ciclistas registrados | Organizador, Administrador |
| ms-inscripciones | Ciclistas | GET | /api/ciclistas/{id} | Consultar los datos de un ciclista | Organizador, Administrador |
| ms-inscripciones | Inscripciones | POST | /api/inscripciones | Inscribirse en una carrera: validar, asignar categoría y dorsal, y generar el cobro | Ciclista |
| ms-inscripciones | Inscripciones | GET | /api/inscripciones/mias | Consultar las inscripciones propias con estado, dorsal y pago | Ciclista |
| ms-inscripciones | Inscripciones | GET | /api/inscripciones/{id} | Consultar una inscripción | Ciclista (propio), Organizador, Administrador |
| ms-inscripciones | Inscripciones | GET | /api/inscripciones?carreraId={id}&estado={estado} | Listar las inscripciones de una carrera por estado | Organizador, Administrador |
| ms-inscripciones | Inscripciones | PATCH | /api/inscripciones/{id}/cancelacion | Cancelar una inscripción e indicar si corresponde reembolso (`conReembolso`: estaba CONFIRMADA y faltan 72 h o más). El reembolso no se pide a ms-pagos: F10 **no implementado (prioridad Baja)** | Ciclista (propio) |
| ms-inscripciones | Inscripciones | PATCH | /api/inscripciones/{id}/confirmacion | Confirmar una inscripción por pago aprobado (idempotente) | Servicio interno (ms-pagos) |
| ms-inscripciones | Padrón | GET | /api/inscripciones/padron?carreraId={id} | Obtener el padrón de inscriptos confirmados con dorsal y categoría | Servicio interno (ms-resultados) |
| ms-inscripciones | Padrón | GET | /api/inscripciones/confirmada?ciclistaId={id}&fecha={fecha} | Obtener las inscripciones confirmadas de un ciclista en carreras de esa fecha (lista: 0, 1 o más; ms-resultados aplica RN11) | Servicio interno (ms-resultados) |

## ms-pagos
| Microservicio | Recurso | Método HTTP | Endpoint | Operación de negocio | Seguridad |
|---|---|---|---|---|---|
| ms-pagos | Pagos | POST | /api/pagos | Generar el cobro de una inscripción PENDIENTE_PAGO en Mercado Pago y devolver el enlace de pago (si ya hay uno pendiente, devuelve el mismo) | Ciclista (propio: ms-pagos consulta la inscripción a ms-inscripciones con el token del ciclista) |
| ms-pagos | Pagos | GET | /api/pagos/{id} | Consultar el estado de un pago | Ciclista (propio), Administrador |
| ms-pagos | Pagos | GET | /api/pagos?inscripcionId={id} | Consultar los pagos de una inscripción — **no implementado** (el estado se consulta con `GET /api/pagos/{id}`) | Ciclista (propio), Organizador, Administrador |
| ms-pagos | Pagos | GET | /api/pagos?estado={estado} | Listar pagos por estado — **no implementado** | Administrador |
| ms-pagos | Notificaciones | POST | /api/pagos/webhook | Recibir el aviso de Mercado Pago, verificar el pago y confirmar la inscripción | Público (se verifica consultando a Mercado Pago) |
| ms-pagos | Pagos manuales | POST | /api/pagos/manuales | Registrar un pago en efectivo o transferencia pendiente de validación — **no implementado (prioridad Baja)** (F19) | Organizador |
| ms-pagos | Pagos manuales | PATCH | /api/pagos/{id}/validacion | Validar un pago manual y confirmar la inscripción — **no implementado (prioridad Baja)** (F19) | Administrador |
| ms-pagos | Pagos manuales | PATCH | /api/pagos/{id}/rechazo | Rechazar un pago manual — **no implementado (prioridad Baja)** (F19) | Administrador |
| ms-pagos | Reembolsos | POST | /api/pagos/{id}/reembolso | Devolver el total de un pago por el mismo medio — **no implementado (prioridad Baja)** (F10) | Servicio interno (ms-inscripciones) |

## ms-resultados
| Microservicio | Recurso | Método HTTP | Endpoint | Operación de negocio | Seguridad |
|---|---|---|---|---|---|
| ms-resultados | Lecturas | POST | /api/lecturas | Registrar una lectura del chip e identificarla como salida, checkpoint o llegada | Chip |
| ms-resultados | Lecturas | GET | /api/lecturas?carreraId={id}&ciclistaId={id} | Consultar las lecturas registradas de una carrera o de un ciclista | Organizador, Administrador |
| ms-resultados | Tiempos | GET | /api/resultados/carreras/{carreraId}/tiempos?estado={estado} | Listar los tiempos de una carrera por estado (en carrera, validado, en revisión, DNF) | Organizador, Administrador |
| ms-resultados | Tiempos | GET | /api/resultados/tiempos/{id} | Consultar el detalle de un tiempo con sus lecturas e inconsistencias | Organizador, Administrador |
| ms-resultados | Tiempos | PATCH | /api/resultados/tiempos/{id}/validacion | Validar un tiempo que estaba en revisión | Administrador |
| ms-resultados | Tiempos | PATCH | /api/resultados/tiempos/{id}/correccion | Corregir la salida o la llegada de un tiempo en revisión, con motivo | Administrador |
| ms-resultados | Tiempos | PATCH | /api/resultados/tiempos/{id}/descarte | Descartar un tiempo en revisión y marcar al ciclista como DNF | Administrador |
| ms-resultados | Cronometraje | PATCH | /api/resultados/carreras/{carreraId}/cierre | Cerrar el cronometraje y marcar DNF y DNS | Organizador |
| ms-resultados | Clasificación | GET | /api/resultados/carreras/{carreraId}/preliminar | Consultar la clasificación preliminar por categoría antes de publicarla | Organizador, Administrador |
| ms-resultados | Clasificación | PATCH | /api/resultados/carreras/{carreraId}/publicacion | Publicar la clasificación oficial (sin tiempos en revisión) | Administrador |
| ms-resultados | Clasificación | GET | /api/resultados/carreras/{carreraId} | Consultar los resultados publicados de una carrera | Público |
| ms-resultados | Clasificación | GET | /api/resultados/carreras/{carreraId}/categorias/{idCategoria} | Consultar la clasificación publicada de una categoría | Público |
| ms-resultados | Clasificación | GET | /api/resultados/mios | Consultar los resultados propios en las carreras corridas | Ciclista |

Las filas de prioridad Baja (cambios de carrera, pagos manuales, reembolsos) solo se implementan si sobra tiempo.

**No implementados**: los de prioridad Baja (F10, F19, F20) y las dos consultas de pagos por inscripción y por estado, marcados en las tablas. `GET /api/lecturas` exige `carreraId`; `ciclistaId` es opcional. `GET /api/resultados/mios` devuelve solo resultados ya publicados.

**Detalles de ms-resultados**: `POST /api/lecturas` responde 201 si registra la lectura y 200 si es repetida y se ignora (RN14). La revisión (validación, corrección, descarte) se hace con el cronometraje ya cerrado (409 si sigue abierto), así una lectura tardía no pisa la decisión del administrador. Validar y descartar reciben `{"motivo": "..."}`; corregir, `{"salida": ..., "llegada": ..., "motivo": "..."}` (la hora que no se manda no cambia).
