# Modelo de datos

Diagrama Entidad-Relación: `diagramas/der.puml` (imagen: `diagramas/der.png`). Notación: `<<PK>>` clave primaria, `<<FK>>` clave foránea, `<<UK>>` única, `<<REF>>` referencia lógica a otra base (sin FK física, se valida por API).

Cuatro bases PostgreSQL, una por microservicio. Cada microservicio es el único dueño de su base. La base de Keycloak (keycloak-db) la administra Keycloak.

## db-carreras (ms-carreras)
| Entidad | Contenido | Claves y restricciones |
|---|---|---|
| circuito | nombre, distancia_km, trazado (texto devuelto por OSRM), fecha_trazado | PK id |
| punto_control | circuito, orden, tipo (SALIDA, CHECKPOINT, LLEGADA), latitud, longitud | FK circuito_id; UK (circuito_id, orden) |
| carrera | circuito, nombre, fecha, precio, tiempo_limite_min, estado (BORRADOR, PUBLICADA) | FK circuito_id |
| tanda | carrera, número, hora_largada | FK carrera_id; UK (carrera_id, numero) |
| categoria | carrera, tanda, nombre, género (M, F), edad_min, edad_max (99 = sin tope, para categorías como 60+ o 45+), dorsal_desde, dorsal_hasta | FK carrera_id, tanda_id |
| cambio_carrera | carrera, datos_propuestos (jsonb), estado, quién y cuándo lo pidió y resolvió | FK carrera_id (solo si se implementa F20) |

Cardinalidades: circuito 1 – 1..N punto_control; circuito 1 – 0..N carrera; carrera 1 – 1..N tanda; carrera 1 – 1..N categoria; tanda 1 – 1..N categoria; carrera 1 – 0..N cambio_carrera.

## db-inscripciones (ms-inscripciones)
| Entidad | Contenido | Claves y restricciones |
|---|---|---|
| ciclista | keycloak_id, documento, nombre, apellido, fecha_nacimiento, género (M, F), email | UK keycloak_id; UK documento |
| inscripcion | ciclista, carrera, categoría (id y nombre copiado), fecha_carrera, largada (fecha + hora de la tanda de la categoría, copiada), precio, dorsal, estado (PENDIENTE_PAGO, CONFIRMADA, VENCIDA, CANCELADA), fecha_inscripcion, vence_en, pago, fecha_cancelacion, con_reembolso | FK ciclista_id; REF carrera_id, categoria_id, pago_id; índices únicos parciales (solo estados activos): (carrera_id, ciclista_id) y (carrera_id, dorsal) |

Cardinalidad: ciclista 1 – 0..N inscripcion.

## db-pagos (ms-pagos)
| Entidad | Contenido | Claves y restricciones |
|---|---|---|
| pago | inscripción, ciclista_keycloak_id, monto, estado (PENDIENTE, APROBADO, RECHAZADO), mp_preference_id, mp_payment_id, link_pago, fecha_creacion, fecha_actualizacion, aviso_pendiente (falta confirmar la inscripción: se reintenta), para_reembolso (RN08: pago aprobado sobre una inscripción vencida o cancelada) | REF inscripcion_id; UK mp_payment_id |

Implementado (etapa 5): una sola tabla. La idempotencia del webhook sale del estado del pago (un aviso de un pago ya APROBADO no cambia nada) y de `mp_payment_id` único; el aviso pendiente es una marca en el pago en vez de una tabla aparte. Pagos manuales (F19) y reembolsos (F10) no se implementan: sin medio, registrado_por, validado_por ni tabla `reembolso`.

## db-resultados (ms-resultados)
| Entidad | Contenido | Claves y restricciones |
|---|---|---|
| cronometraje_carrera | estado del cronometraje (ABIERTO, CERRADO, PUBLICADO), copia de fecha, distancia y tiempo límite | PK = carrera_id (REF) |
| punto_control_copia | copia de los puntos de control del circuito | FK carrera_id; UK (carrera_id, orden) |
| participante | copia del padrón: ciclista, inscripción, dorsal, nombre, categoría, hora de largada de la tanda | FK carrera_id; UK (carrera_id, ciclista_id); UK (carrera_id, dorsal) |
| lectura | participante, punto_orden, tipo, latitud, longitud, momento, recibida_en, fuera_de_orden | FK participante_id; UK (participante_id, punto_orden) |
| tiempo | salida, llegada, tiempo_total_seg, velocidad_kmh, estado (EN_CARRERA, VALIDADO, EN_REVISION, DNF, DNS, DESCARTADO), observaciones, revisión | FK participante_id, UK |
| resultado_publicado | posición, tiempo, dif_anterior_seg, dif_primero_seg, condición, categoría | FK carrera_id, participante_id (UK) |

Implementado (etapa 6): la tabla del cronometraje se llama `cronometraje`; `participante` guarda además `fecha_carrera` (para RN11 sin consultar a otro servicio), `largada` y `keycloak_id` (el `sub` del ciclista, para `GET /api/resultados/mios`; viene en el padrón); `resultado_publicado` guarda la fila tal como se publicó (condición CLASIFICADO o DNF) y la categoría sale del participante.

Cardinalidades: cronometraje_carrera 1 – 1..N punto_control_copia; 1 – 0..N participante; 1 – 0..N resultado_publicado. participante 1 – 0..N lectura; 1 – 0..1 tiempo; 1 – 0..1 resultado_publicado.

## Decisiones de persistencia
1. **Una base por microservicio**: cada servicio evoluciona y falla sin afectar los datos de otro; queda claro quién es dueño de cada dato.
2. **Referencias lógicas** en lugar de FK entre bases: la existencia de datos de otro servicio se valida por su API.
3. **Copias en el momento de uso**: la inscripción guarda nombre de categoría, fecha y precio; ms-resultados copia el padrón y los puntos de control al abrir el cronometraje. Un cambio posterior no altera la historia y el día de la carrera ms-resultados funciona aunque otros servicios no respondan.
4. **Restricciones únicas que hacen cumplir reglas**: dorsal único por carrera, una lectura por punto y participante (las repetidas se ignoran), un tiempo por participante, `mp_payment_id` y `mp_notification_id` únicos (webhook idempotente). Una sola inscripción activa por ciclista y carrera con índices únicos parciales de PostgreSQL (estados PENDIENTE_PAGO y CONFIRMADA), creados por script SQL.
5. **Estados como texto** (enums de Java guardados como varchar).
6. **Fechas con zona horaria** (timestamptz) y tiempos en segundos.
7. **Resultados publicados guardados aparte** (`resultado_publicado`) para que sean inmutables.
8. **Spring Data JPA**; el esquema lo genera JPA desde las entidades y los datos de prueba se cargan con scripts SQL al iniciar.

## Datos iniciales (scripts SQL)
- "Carrera UTN FRC" (fecha = CURRENT_DATE) con circuito, categorías (las de la tabla D21 de `docs/00-decisiones.md`), tanda e inscriptos CONFIRMADOS, y su padrón en ms-resultados. Necesaria para probar el cronometraje en vivo.
- Los ciclistas A, B y C de la comprobación C5 son ciclista1, ciclista2 y ciclista3, los tres en la categoría Elite / Sub23 (género M, 19–29 años al 31/12, dorsales 1–99). Tienen que estar en la misma categoría para que C6 muestre la clasificación con diferencias.
- Una inscripción PENDIENTE_PAGO con vencimiento pasado (prueba de RN06).
- Una inscripción CONFIRMADA en una carrera que empieza en menos de 72 h (cancelación sin reembolso).
- Los ids deben coincidir entre los scripts de cada base y los usuarios del realm de Keycloak (ciclista1, ciclista2, ciclista3, organizador1, admin1).

### db-carreras (`ms-carreras/src/main/resources/data.sql`, hecho en la etapa 3)
Se ejecuta en cada arranque y no duplica nada (ids fijos con `ON CONFLICT`). Las fechas se recalculan siempre a partir de "hoy" en hora de Córdoba.

| Id | Qué es | Fecha | Tandas |
|---|---|---|---|
| Circuito 1 | "Ciudad Universitaria" (puntos en el Parque Sarmiento, al lado de CU), cerrado (salida = llegada), 2 checkpoints, 5,366 km (de OSRM) | — | — |
| Carrera 1 | "Carrera UTN FRC" (D18). Tiempo límite 900 min, para que no se cierre sola antes de la demo | hoy | 1: 08:00, todas las categorías |
| Carrera 2 | "Carrera en dos días": cancelación sin reembolso (faltan menos de 72 h) | hoy + 2 | 2: 09:00, todas |
| Carrera 3 | "Gran Fondo Córdoba", inscripciones abiertas | hoy + 30 | 3: 09:00 varones; 4: 09:05 damas |

Las tres están PUBLICADAS y tienen las 13 categorías de D21. Id de la categoría = id de la carrera × 100 + número de fila de la tabla D21. Por ejemplo, Elite / Sub23 (fila 3) es 103, 203 y 303.

### db-inscripciones (`ms-inscripciones/src/main/resources/data.sql`, hecho en la etapa 4)
Mismo criterio: ids fijos con `ON CONFLICT` y fechas recalculadas en cada arranque. El script crea además los dos índices únicos parciales (RN03 y RN05). `keycloak_id` es el id fijo del usuario en `keycloak/realm-export.json` (el `sub` del token): `11111111-1111-1111-1111-111111111111` para ciclista1, `22222222-...` para ciclista2 y `33333333-...` para ciclista3.

| Id | Qué es |
|---|---|
| Ciclistas 1, 2, 3 | ciclista1, ciclista2 y ciclista3: perfil completo, varones nacidos en 2000, 1999 y 2001 (Elite / Sub23) |
| Inscripciones 1, 2, 3 | ciclista1, 2 y 3 (Tano Martinoli, Franco Pesci y Diego Serrano) CONFIRMADOS en la "Carrera UTN FRC" (carrera 1, categoría 103), dorsales 1, 2 y 3 (D18) |
| Inscripción 4 | ciclista2 PENDIENTE_PAGO en la carrera 2 con el plazo vencido: la tarea programada la pasa a VENCIDA al arrancar (RN06) |
| Inscripción 5 | ciclista3 CONFIRMADO en la carrera 2: al cancelarla no hay reembolso (faltan menos de 72 h, RN09) |

### db-resultados (`ms-resultados/src/main/resources/data.sql`, hecho en la etapa 6)
Mismo criterio: ids fijos con `ON CONFLICT` y fecha y largada recalculadas en cada arranque. Es la copia que ms-resultados haría al abrir el cronometraje, cargada de antemano para no depender de los otros servicios el día de la demo.

| Qué | Contenido |
|---|---|
| Cronometraje de la carrera 1 | ABIERTO, fecha hoy, 5,366 km, tiempo límite 900 min (se cierra solo a las 23:00) |
| Puntos de control 1–4 | Copia del circuito 1: salida, dos checkpoints y llegada en el mismo lugar que la salida |
| Participantes 1–3 | ciclista1, 2 y 3 (ids 1, 2, 3 de ms-inscripciones, con su `keycloak_id`), dorsales 1–3, Elite / Sub23 (103), largada hoy 08:00 |

Las lecturas y los tiempos de una demo quedan guardados: para repetirla desde cero, `docker compose down -v`.
