# Colección de pruebas y comprobaciones

## Colección
- Postman v2.1 en `docs/postman/`: `carreras-ciclismo.postman_collection.json` y `local.postman_environment.json`.
- Ejecución: Collection Runner de Postman o `newman run carreras-ciclismo.postman_collection.json -e local.postman_environment.json`.
- Todas las solicitudes van contra el gateway.

### Carpetas (orden de ejecución)
| Carpeta | Contenido |
|---|---|
| 00 Autenticación | Tokens de ciclista1, ciclista2, organizador1, admin1 y del chip |
| 01 Preparación de la carrera | Circuito con OSRM, carrera, tandas, categorías (de la tabla D21 de `docs/00-decisiones.md`, incluida la que le corresponde a ciclista1), publicación, consulta pública |
| 02 Inscripción y pago | Perfil, inscripción, enlace de pago, pago en sandbox (paso manual), inscripción CONFIRMADA |
| 03 Cronometraje | Lecturas de varios ciclistas en la "Carrera de hoy" y cierre del cronometraje |
| 04 Revisión y resultados | Tiempos en revisión, validación/corrección/descarte, preliminar, publicación, consulta pública |
| 05 Cancelaciones | Con y sin reembolso |
| 06 Reglas de negocio | Casos negativos |
| 07 Seguridad | Casos negativos |
| 08 Integraciones | OSRM, webhook, pago rechazado, servicio caído |

Nombre de cada solicitud: paso + regla, por ejemplo `P2 · Inscripción duplicada → 409 [RN03]`. Cada una tiene tests (`pm.test`) de código HTTP, campos y estados.

### Variables
- Entorno: `baseUrl` (http://localhost:8080), `keycloakUrl` (http://localhost:8180), `realm` (carreras), `clientId` (carreras-api), usuarios y contraseñas de prueba, secreto del chip, coordenadas del circuito, fecha de la carrera futura (hoy + 7 días, por script).
- Generadas en la ejecución: tokens, `circuitoId`, `carreraId`, `categoriaId`, `inscripcionId`, `pagoId`, `tiempoId`, `linkPago`.
- Script a nivel de colección que renueva el token vencido (duran 5 minutos).

### Datos iniciales que usa
Ver `docs/05-datos.md`: "Carrera de hoy" con confirmados, inscripción con vencimiento pasado, inscripción confirmada a menos de 72 h.

## Escenarios
### Positivos (proceso principal)
| Escenario | Esperado | Referencia |
|---|---|---|
| Visitante consulta carreras | 200 | F04 |
| Organizador crea circuito | 201, distancia > 0 | F02, RN10 |
| Carrera, tandas, categorías, publicación | PUBLICADA | F03 |
| Ciclista se inscribe | 201, PENDIENTE_PAGO, categoría y dorsal | F05, RN04, RN05 |
| Pago en sandbox + webhook | pago APROBADO, inscripción CONFIRMADA | F06, F07, RN07, RN08 |
| Lecturas del chip | 201, tipo asignado | F11, RN11, RN12 |
| Lecturas completas y velocidad válida | VALIDADO | F12, RN15, RN16 |
| Cierre del cronometraje | DNF / DNS | F13, RN17 |
| Admin valida tiempo en revisión | VALIDADO | F15 |
| Clasificación preliminar | ordenada, con diferencias, DNF al final | F14, RN18 |
| Publicación y consulta pública | 200 | F16, F17, RN19 |
| Cancelación con 72 h o más | CANCELADA con reembolso | F09, F10, RN09 |

### Negativos
| Escenario | Esperado | Referencia |
|---|---|---|
| Carrera no publicada o inscripción cerrada | 409 | RN01 |
| Perfil incompleto | 422 | RN02 |
| Inscripción duplicada | 409 | RN03 |
| Sin categoría para edad/género: ciclista menor de 15 al 31/12 (nacido en 2012 o después si la carrera es en 2026) | 422 | RN04 |
| Categoría con rango de edad superpuesto a otra del mismo género y carrera | 422 | D22 |
| Inscripción impaga vencida | VENCIDA, dorsal liberado | F08, RN06 |
| Cancelación con menos de 72 h | CANCELADA sin reembolso | RN09 |
| Lectura sin inscripción confirmada hoy | 422 | RN11 |
| Lectura lejos del circuito | 422 | RN12 |
| Lectura repetida | se ignora | RN14 |
| Checkpoint omitido o velocidad imposible | EN_REVISION | RN14, RN16 |
| Publicar con tiempos en revisión | 409 | RN19 |
| Sin token / token vencido o alterado | 401 | RN20 |
| Ciclista envía lectura (chip sí puede) | 403 / 201 | RN20 |
| Ciclista ve inscripción ajena | 403 | RN20 |
| Organizador publica resultados | 403 | RN20 |
| Token de usuario contra endpoint interno | 403 | RN20 |
| OSRM sin ruta posible (punto en el mar) | 502, circuito no se guarda | RN10 |
| Webhook duplicado | sin cambios (idempotente) | RN07 |
| Webhook con pago inexistente | se ignora y se registra | RN07 |
| Pago rechazado (tarjeta de prueba de rechazo) | RECHAZADO, puede reintentar | P6 |
| ms-carreras detenido, nueva inscripción | 503 con formato estándar, sin datos a medias | — |

## Comprobaciones del compromiso (las que probablemente use la cátedra)
| # | Condición inicial | Acción | Resultado esperado | Referencia |
|---|---|---|---|---|
| C1 | Repo clonado, `.env` completo, nada corriendo | `./build.sh` y `docker compose up -d` | Todo healthy; realm importado; `GET /api/carreras` 200 | Despliegue, F04 |
| C2 | Token de organizador1 | Crear circuito, carrera, tandas, categorías y publicar | Circuito 201 con distancia de OSRM; carrera PUBLICADA visible sin token | F02, F03, F04, RN10 |
| C3 | Carrera de C2 y ciclista1 con perfil | Inscribirse dos veces | 201 PENDIENTE_PAGO con categoría, dorsal y vencimiento 48 h; la segunda 409 | F05, RN01, RN03–RN05 |
| C4 | Inscripción de C3 | Pagar en sandbox | Webhook → pago APROBADO, inscripción CONFIRMADA | F06, F07, RN07, RN08 |
| C5 | "Carrera de hoy" con ciclistas A, B, C y token del chip | Lecturas: A completo, B sin un checkpoint, C solo salida, una lejana; cerrar cronometraje | Lejana 422; A VALIDADO (llegada − salida); B EN_REVISION; C DNF | F11–F13, RN11, RN12, RN15–RN17 |
| C6 | Tiempos de C5 y token de admin1 | Publicar, validar B, publicar, consultar sin token | 409; luego 200; clasificación ordenada con diferencias y DNF al final | F14–F17, RN18, RN19 |
| C7 | Tokens de ciclista1, ciclista2 y chip | Inscripción sin token; lectura con ciclista; inscripción ajena; lectura con chip | 401; 403; 403; 201 | RN20 |

C4 depende de Internet y de un paso manual en el checkout: llevar grabado o capturado un pago exitoso.
