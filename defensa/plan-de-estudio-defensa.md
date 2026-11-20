# Plan de estudio para la defensa (TPI 2026 · Carreras de ciclismo)

## 0. Cómo te evalúan (rúbrica, 105 pts)
| Criterio | Pts | Qué tenés que poder mostrar/explicar |
|---|---|---|
| NEG-01 Proceso central | 15 | Inscripción → pago → cronometraje → resultados, de punta a punta, sin pasos improvisados |
| ARQ-01 Arquitectura | 12 | Por qué 4 microservicios, límites, una base por servicio, sin compartir modelos |
| INT-01 Integración | 12 | Quién llama a quién, timeouts, 502/503, reintentos del webhook, un error controlado en vivo |
| TEC-01 Calidad técnica | 10 | Capas controller→service→repo, validación, errores uniformes (commons), tests de reglas |
| INF-01 Persistencia/despliegue | 10 | Levantar desde cero con Docker Compose, .env, README, datos iniciales |
| NEG-02 Reglas de negocio | 10 | RN01–RN20 trazables a código (`// RNxx`) y a tests |
| SEG-01 Seguridad | 8 | Keycloak, JWT, roles, 401 vs 403, doble validación, propiedad |
| ALC-01 Alcance | 8 | Lo prometido = lo implementado = lo demostrado |
| DES-01 Desafío | 5 | Cronometraje automático con lecturas mínimas, consistencia sin base compartida |
| PRE-01 Defensa | 5 | Todos responden todo; límites explicados con honestidad |
| API-01 Postman | 5 | Colección positiva + negativa, parametrizada |
| DOC-01 Apreciación docente | 5 | Cómo gestionaron dificultades y devoluciones (el pedido de cronometraje automático y el patrón State cuentan acá) |

Clave: "no alcanza con afirmar, debe poder verificarse". Cada afirmación → demo, código o doc.

## 1. Orden de estudio (6 bloques)
1. **El problema y el proceso central** (01-vision, 02-alcance, 09-compromiso). Poder contarlo en 1 minuto.
2. **Arquitectura C1/C2** (03-arquitectura + diagramas). Dibujarlo de memoria: actores, 4 ms, gateway, Keycloak, 5 bases, OSRM, MP, ngrok, commons.
3. **Seguridad** (06 + preguntas de Keycloak en guia-para-repasar). Es lo que más se usa en todo el TP.
4. **Datos y consistencia** (05): referencias lógicas, copias, índices únicos parciales, idempotencia.
5. **Reglas de negocio y State** (02 sección 2 + mapa-del-codigo). Para cada RN: dónde está, qué rechaza, qué test.
6. **Despliegue y demo** (07, 08, guion-demo). Ensayar C1–C7 con las manos.

## 2. Los 8 conceptos que sí o sí tenés que dominar
1. **Por qué microservicios así**: se parten por responsabilidad del dominio (carreras / inscripciones / pagos / resultados), cada uno dueño de sus datos.
2. **Gateway**: entrada única, ruteo, Security Filter; los servicios no publican puertos.
3. **JWT + Keycloak**: realm, cliente, rol, usuario; password grant (personas, solo para Postman) vs client credentials (chip y servicios); firma RS256 verificada con JWKS sin llamar a Keycloak cada vez; token de 5 min; roles en `realm_access.roles` → `ROLE_*` (KeycloakRolesConverter en commons).
4. **401 vs 403**: 401 = sin token/inválido/vencido; 403 = token válido pero rol insuficiente o recurso ajeno.
5. **Doble validación (defensa en profundidad)**: gateway por rol de ruta; cada servicio re-valida y controla propiedad (`sub` = dueño).
6. **Webhook confiable**: público, no se cree el cuerpo → se consulta a Mercado Pago (RN07); idempotente por `mp_notification_id`/`mp_payment_id` únicos; aviso a inscripciones con reintentos (tabla `aviso_confirmacion`).
7. **Cronometraje automático**: lectura {ciclista, lat, lon, hora} → carrera inferida de la inscripción confirmada del día (RN11) → punto de control más cercano ≤50 m (RN12) → salida/checkpoint/llegada (RN13) → tiempo = llegada − salida (RN15) → plausibilidad 5–60 km/h y checkpoints (RN16) → VALIDADO o EN_REVISION.
8. **Patrón State** (D19): `EstadoInscripcion` enum con `confirmar/vencer/cancelar`; la entidad delega, el service no compara estados. Enum y no clase por estado porque no guardan datos y JPA lo persiste directo.

## 3. Reglas de negocio en una línea (para recitar)
RN01 publicada y ≥24 h · RN02 perfil completo · RN03 sin duplicado activo (409) · RN04 categoría por edad al 31/12 + género (422) · RN05 dorsal único en rango · RN06 48 h sin pago → VENCIDA, libera dorsal · RN07 webhook verificado e idempotente · RN08 solo PENDIENTE_PAGO se confirma · RN09 cancelar siempre antes de largada; reembolso total solo ≥72 h · RN10 salida+llegada obligatorias, OSRM traza (502 si falla) · RN11–RN14 lecturas · RN15 tiempo · RN16 plausibilidad · RN17 DNF/DNS al cerrar · RN18 clasificación por categoría, DNF al final · RN19 solo admin publica, sin tiempos en revisión (409) · RN20 acceso por rol y propiedad.

## 4. Preguntas trampa probables (y por dónde responder)
- **"¿Por qué no una sola base?"** Independencia y dueño claro del dato; referencias lógicas, sin FK entre bases; precio: hay que copiar datos (D10).
- **"¿Qué pasa si ms-carreras se cae el día de la carrera?"** ms-resultados usa copias (`punto_control_copia`, `participante`). Inscribirse sí falla con 503, sin datos a medias.
- **"¿Y si llega el webhook dos veces / de un pago falso?"** Idempotencia por UK; se verifica contra MP; pago inexistente se ignora y se registra.
- **"Pagó pero la inscripción ya venció"** RN08: no se reactiva, el pago queda para reembolso.
- **"¿Por qué commons no tiene DTOs?"** Acoplaría los servicios. Solo lo idéntico: errores, excepciones, roles. Gateway no la usa (WebFlux).
- **"¿Por qué validan el JWT dos veces?"** Defensa en profundidad; servicios accesibles solo por red interna igual exigen token.
- **"¿Qué NO hicieron y por qué?"** Frontend, chips reales, campo, tiempo real, notificaciones. F10/F19/F20 son opcionales (D16): decirlo con honestidad.
- **"¿Por qué ngrok?"** MP necesita URL pública para el webhook y corre en local.
- **"¿Qué dificultades tuvieron?"** Contarlo como historia: cronometraje automático pedido por la cátedra, Boot 4 vs apuntes, regla 24 h vs probar en vivo (seed "Carrera UTN FRC"), 401/403 con cuerpo vacío detectado en commons (D20).

## 5. Estado real del proyecto (ojo: lo que esté sin hacer, no lo prometas)
Según `mapa-del-codigo.md`: commons, docker-compose base, Keycloak y ms-carreras están hechos y mapeados. **Faltan por implementar/mapear**: ms-inscripciones, ms-pagos, ms-resultados, api-gateway, Postman y README final. Para la defensa necesitás esas partes funcionando (son NEG-01, INT-01 y gran parte de NEG-02). Priorizá el proceso central antes que estudiar detalles finos.

## 6. Preguntas pendientes de repasar (guia-para-repasar.md)
Compose: depends_on vs service_healthy · healthcheck de Keycloak con bash · down vs down -v · base por servicio · ancla &postgres y `<<:` · .env y por qué no se versiona · ports vs red interna.
Keycloak: realm/cliente/rol/usuario · password vs client credentials · público vs confidencial · partes del JWT · issuer y KC_HOSTNAME · JWKS · por qué 5 min.

## 7. Plan de ensayo (últimos días)
1. Día 1: bloques 1–3, dibujar C2 de memoria, responder las preguntas de Keycloak en voz alta.
2. Día 2: bloques 4–5, para cada RN abrir el código y decir "controller → service → regla → test" en <30 s.
3. Día 3: bloque 6, levantar todo desde cero (`down -v`, `./build.sh`, `up -d`), correr Postman C1–C7 cronometrado.
4. Día 4: ensayo completo de 30 min con los tres, rotando quién explica qué; que cada uno conteste sobre la parte de otro.
5. Víspera: imágenes con `docker save`, `.env` probado, pago de respaldo (captura), diagramas abiertos, "Carrera UTN FRC" con fecha de hoy.

## 8. Tips para causar buena impresión
- Empezá por el problema y el flujo central, no por tecnologías.
- Cada decisión con su "por qué" y su alternativa descartada (DES-01, ARQ-01).
- Si algo falla en la demo, mostrá el plan B con calma (tabla "Si algo falla" del guion): se valora más que el pánico.
- Reconocé límites antes de que te los marquen.
- Mostrá siempre el `// RNxx` al abrir código.
