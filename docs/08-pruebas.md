# Colección de pruebas y comprobaciones

## Colección
- Postman v2.1 en `docs/postman/`: `carreras-ciclismo.postman_collection.json` (colección) y `local.postman_environment.json` (environment "local (gateway)").
- Todas las solicitudes van contra el gateway (`http://localhost:8080`). 52 pedidos, cada uno con un test del código HTTP esperado y, en los importantes, del contenido (estado, tipo de punto, posiciones, diferencias).
- Está pensada para correr **entera y en orden, una vez, sobre los datos iniciales**: usa la "Carrera UTN FRC", que solo se puede cronometrar una vez. Para repetirla: `docker compose down -v` y `docker compose up -d --wait`.
- Necesita Internet: crea un circuito con OSRM y un cobro en Mercado Pago (sandbox).

### Cómo correrla
**Con Newman** (línea de comandos; necesita Node.js), desde la raíz del repositorio:
```bash
docker compose down -v
docker compose up -d --wait
npx newman run docs/postman/carreras-ciclismo.postman_collection.json -e docs/postman/local.postman_environment.json
```
Resultado esperado: 52 pedidos y 79 aserciones, 0 fallidas (unos 15 segundos).

**Con Postman**: *Import* → elegir los dos archivos de `docs/postman/`. Arriba a la derecha, seleccionar el environment **local (gateway)**. Para correr todo: clic derecho en la colección → *Run collection* → *Run*. También se pueden mandar los pedidos de a uno, en orden.

### El pago real (paso manual)
La carpeta **03 Pago** pide el enlace (`linkPago` queda guardado en el environment) y consulta el estado, que da PENDIENTE. Para completar el pago: abrir `linkPago` en el navegador, pagar con el usuario comprador de prueba de Mercado Pago y volver a mandar **F06 · Consultar el estado del pago**: da APROBADO y la inscripción queda CONFIRMADA. El aviso de Mercado Pago llega por ngrok y se ve en `http://localhost:4040`.

### Carpetas (orden de la demo)
| Carpeta | Contenido |
|---|---|
| 00 Tokens | Tokens de ciclista1, ciclista2, organizador1, admin1 y del chip. Un script de test los guarda en el environment. Duran 5 minutos: si algo da 401, volver a correr esta carpeta |
| 01 Carreras | Consulta pública; circuito con OSRM, carrera, categoría, tanda y publicación (organizador1) |
| 02 Inscripción | Perfil, inscripción de ciclista1 (PENDIENTE_PAGO, Elite / Sub23, dorsal 1) y mis inscripciones |
| 03 Pago | Enlace de pago de Mercado Pago, estado del pago y webhook de un pago inexistente (200, se ignora) |
| 04 Cronometraje | Lecturas del chip en la "Carrera UTN FRC": Tano completa, Franco sin el checkpoint 2, Diego abandona; repetida (200), lejana (422); lecturas de Tano; cierre (Tano VALIDADO, Franco EN_REVISION, Diego DNF) |
| 05 Revisión y resultados | Preliminar, tiempos en revisión, publicar con B en revisión (409), corrección de B, publicación, consulta pública y mis resultados |
| 06 Seguridad y errores | 401 (sin token, token alterado), 403 (lectura de ciclista, inscripción ajena, endpoint interno con token de usuario, organizador publica, ciclista consulta lecturas), 409 (inscripción duplicada, publicar dos veces), 422 (lectura sin inscripción hoy, categoría superpuesta) |

Nombre de cada pedido: funcionalidad o caso + regla, por ejemplo `F11 · A llegada en el lugar de la salida [RN13]`.

### Variables
- Environment: `baseUrl` (http://localhost:8080), `keycloakUrl` (http://localhost:8180), `realm`, `clientId` (carreras-api), los usuarios, `password` y `chipSecret` (los valores de `.env.example`; si `.env` usa otros, cambiarlos acá).
- Generadas al correr: los tokens (`tokenCiclista1`, `tokenOrganizador`, `tokenAdmin`, `tokenChip`...), `hoy` y `fechaCarrera` (script de la colección, en hora de Córdoba), `circuitoId`, `carreraId`, `categoriaId`, `inscripcionId`, `pagoId`, `linkPago`, `tiempoId`.

### Datos iniciales que usa
Ver `docs/05-datos.md`: "Carrera UTN FRC" (carrera 1) con ciclista1, 2 y 3 confirmados; inscripción 2 de ciclista2 (para el 403 de inscripción ajena).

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
| C5 | "Carrera UTN FRC" con ciclistas A (Tano), B (Franco), C (Diego) y token del chip | Lecturas: A completo, B sin un checkpoint, C solo salida, una lejana; cerrar cronometraje | Lejana 422; A VALIDADO (llegada − salida); B EN_REVISION; C DNF | F11–F13, RN11, RN12, RN15–RN17 |
| C6 | Tiempos de C5 y token de admin1 | Publicar, validar B, publicar, consultar sin token | 409; luego 200; clasificación ordenada con diferencias y DNF al final | F14–F17, RN18, RN19 |
| C7 | Tokens de ciclista1, ciclista2 y chip | Inscripción sin token; lectura con ciclista; inscripción ajena; lectura con chip | 401; 403; 403; 201 | RN20 |

C4 depende de Internet y de un paso manual en el checkout: llevar grabado o capturado un pago exitoso.
