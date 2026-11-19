# Bloque A — El sistema completo en lenguaje simple (sábado, 1:30 h)

**Cómo ubicar archivos en VS Code:** `Ctrl + P` y escribís el nombre (por ejemplo `CarreraController`). Para buscar un texto en todo el proyecto: `Ctrl + Shift + F` (por ejemplo `RN10` o `@PatchMapping`).

Objetivo: al terminar, poder explicar en 5 minutos qué hace el sistema, cómo está partido y por qué, sin mirar nada.
Apuntes de base: 14 (Diseño de APIs), 18 (ApiClient, solo la parte de C4), 19 (API Gateway).

---

## 1. El problema (5 min)
> **Dónde mirarlo:** `docs/01-vision-y-problema.md` y la sección 3 de `docs/02-alcance-mvp.md` (proceso principal). Imagen del proceso: `docs/diagramas/proceso-principal.png`.

Una carrera amateur de ciclismo se organiza a mano: inscripciones en planillas, pagos por transferencia que alguien chequea, un cronometrista anotando tiempos y una clasificación armada al final en Excel, con errores.

El sistema hace todo eso en un backend:
1. El **organizador** crea el circuito y la carrera.
2. El **ciclista** se inscribe y paga con Mercado Pago.
3. El día de la carrera, un **chip** manda lecturas (quién, dónde, cuándo) y el sistema calcula los tiempos solo. **No hay cronometrista.**
4. El **administrador** revisa los casos raros y publica los resultados.
5. Cualquier **visitante** consulta los resultados.

> Frase para la defensa: "El proceso central es inscripción → pago → cronometraje → resultados. Es lo que no recortamos."

---

## 2. ¿Qué es una API REST? (Apunte 14) (15 min)
> **Dónde mirarlo:** `ms-carreras/src/main/java/ar/edu/utnfc/backend/carreras/controller/CarreraController.java`. Buscá `@RequestMapping("/api/carreras")` arriba y después cada `@GetMapping`, `@PostMapping`, `@PutMapping` y `@PatchMapping`: son las filas de la tabla. Lista completa de endpoints: `docs/04-endpoints.md`.
> Los códigos HTTP: `commons/src/main/java/ar/edu/utnfc/backend/commons/error/GlobalExceptionHandler.java` (cada método traduce una excepción a un código).

Un backend no tiene pantallas: expone **recursos** (carreras, inscripciones, pagos) en URLs, y el cliente opera sobre ellos con **verbos HTTP**.

| Verbo | Para qué | Ejemplo del TP |
|---|---|---|
| GET | Leer | `GET /api/carreras` lista las carreras publicadas |
| POST | Crear | `POST /api/carreras` crea una carrera en borrador |
| PUT | Reemplazar/modificar | `PUT /api/carreras/{id}` |
| PATCH | Cambio parcial, típicamente un cambio de estado | `PATCH /api/carreras/{id}/publicacion` |
| DELETE | Borrar | `DELETE /api/carreras/{id}/categorias/{idCategoria}` |

Reglas del apunte que cumplen: sustantivos en plural (`/carreras`, no `/getCarreras`), jerarquía (`/carreras/{id}/categorias`), JSON, códigos HTTP correctos, documentación con Swagger.

**Por qué `PATCH /publicacion` y no `PUT` con `estado: PUBLICADA`:** publicar no es "editar un campo", es una operación de negocio con condiciones (tener categorías y tandas). Modelarla como un subrecurso deja claro qué se hace y permite validarlo.

### Códigos HTTP que usan (memorizar esta tabla)
| Código | Significa | Cuándo en el TP |
|---|---|---|
| 200 | OK | Consultas y modificaciones |
| 201 + `Location` | Creado, y te digo dónde quedó | Crear carrera, circuito, inscripción |
| 400 | Datos mal formados | Falta un campo, fecha pasada, JSON roto |
| 401 | No sé quién sos | Sin token o token vencido |
| 403 | Sé quién sos, pero no podés | Ciclista que intenta publicar resultados |
| 404 | No existe | Carrera 999 |
| 409 | Choca con el estado actual | Modificar una carrera ya publicada, inscripción duplicada |
| 422 | Datos bien formados pero la regla de negocio lo rechaza | Publicar sin categorías, no hay categoría para tu edad |
| 502 | Un sistema externo falló | OSRM no traza la ruta |
| 503 | Otro microservicio nuestro no responde | ms-carreras caído al inscribirse |

**Pregunta trampa: ¿400 vs 422?** 400: el pedido está mal armado (falta `precio`). 422: el pedido está bien armado pero el negocio dice que no (la carrera no tiene tandas).
**¿409 vs 422?** 409: conflicto con el estado del recurso (ya está publicada). 422: no se cumple una condición de negocio de los datos.

### Versionado (ojo)
El apunte 14 recomienda `/v1/` en la URL. El TP usa `/api/carreras` sin versión. Ver decisión del equipo (agregarlo o justificarlo).

---

## 3. Por qué microservicios y por qué estos cuatro (20 min)
> **Dónde mirarlo:** la raíz del repo: cada carpeta `ms-...` es un microservicio (hoy solo existe `ms-carreras`). Las bases: `docker-compose.yml`, buscá `db-carreras` (cada servicio tiene la suya). Decisiones: `docs/00-decisiones.md`, filas D04, D05 y D10. Modelo de datos: `docs/diagramas/der.png`.

Un **monolito** es una sola aplicación con una sola base. Un sistema de **microservicios** son varias aplicaciones chicas, cada una con su responsabilidad y **su propia base**, que se hablan por HTTP.

| Microservicio | Es dueño de | Reglas que viven ahí |
|---|---|---|
| ms-carreras | Circuitos, carreras, categorías, tandas | Trazado con OSRM (RN10), condiciones para publicar |
| ms-inscripciones | Ciclistas e inscripciones | RN01–RN06, RN08, RN09, patrón State |
| ms-pagos | Pagos, webhook | RN07 (webhook verificado e idempotente) |
| ms-resultados | Lecturas, tiempos, clasificación | RN11–RN19 |

**Criterio de partición:** por **responsabilidad del dominio**, no por capas técnicas. Cada uno tiene datos y reglas propias y podría cambiar sin tocar a los otros.

**¿Por qué cronometraje y resultados juntos?** Los tiempos solo existen para armar la clasificación. Separarlos agregaba un servicio que se la pasaría hablando con el otro, sin una responsabilidad distinta.

**¿Por qué una base por servicio?** Cada servicio es el único dueño de sus datos. Si otro los necesita, los pide por API. Así se evita que un cambio en una tabla rompa otro servicio.
- Consecuencia 1: **no hay claves foráneas entre bases**, hay "referencias lógicas" (la inscripción guarda `carrera_id`, pero la base no puede verificarlo: se valida llamando a ms-carreras).
- Consecuencia 2: **se copian datos** en el momento de usarlos (la inscripción guarda el precio que pagó; ms-resultados copia el padrón y los puntos de control). Sirve para conservar la historia y para que el día de la carrera ms-resultados funcione aunque los otros se caigan.

---

## 4. El API Gateway (Apunte 19) (15 min)
> **Dónde mirarlo:** el gateway todavía no está programado. Rutas: `docs/03-arquitectura.md`, tabla "Rutas del gateway". Para ver que los servicios no publican puertos: en `docker-compose.yml`, el servicio `ms-carreras` no tiene `ports:`.

Es la **puerta única** del sistema (`http://localhost:8080`). El cliente no sabe que hay cuatro servicios: le pega al gateway y este **rutea** según la URL.

| Ruta | Va a |
|---|---|
| `/api/carreras/**`, `/api/circuitos/**` | ms-carreras |
| `/api/inscripciones/**`, `/api/ciclistas/**` | ms-inscripciones |
| `/api/pagos/**` | ms-pagos |
| `/api/resultados/**`, `/api/lecturas/**` | ms-resultados |

Además aplica el **Security Filter**: revisa el token y el rol antes de dejar pasar. Los microservicios **no publican puertos** fuera de Docker: desde afuera solo se entra por el gateway.

> Analogía: el gateway es la recepción de un edificio. Te pide el DNI (token), se fija a qué piso podés ir (rol) y te manda al ascensor correcto (ruteo). Las oficinas no tienen puerta a la calle.

---

## 5. Diagramas C4 (Apunte 18) (10 min)
> **Dónde mirarlo:** `docs/diagramas/c4-carreras-ciclismo.drawio` (con la extensión Draw.io Integration, páginas C1 y C2) o las imágenes `C1-contexto.png` y `C2-contenedores.png` del proyecto.

- **C1 Contexto:** el sistema como una caja, rodeado de actores (visitante, ciclista, organizador, admin, chip) y sistemas externos (Keycloak, Mercado Pago, OSRM).
- **C2 Contenedores:** abre la caja: gateway, 4 microservicios, 4 bases, Keycloak, ngrok, y las flechas de quién llama a quién.

Ejercicio: **dibujá el C2 de memoria** en una hoja. Después compará con `docs/diagramas/c2-contenedores.puml` (o la imagen en el proyecto).

---

## 6. Cómo colaboran en el proceso (10 min)
> **Dónde mirarlo:** `docs/03-arquitectura.md`, tabla "Comunicaciones entre servicios". La única llamada ya programada es ms-carreras → OSRM: `ms-carreras/.../cliente/OsrmClient.java` (método `trazar`).

| Paso | Quién llama a quién | Si el otro no responde |
|---|---|---|
| Crear circuito | ms-carreras → OSRM | 502, no se guarda nada |
| Inscribirse | ms-inscripciones → ms-carreras (precio, categorías) | 503, no se crea la inscripción |
| Generar el cobro | ms-inscripciones → ms-pagos → Mercado Pago | 503 / 502 |
| Pago aprobado | Mercado Pago → ngrok → gateway → ms-pagos → ms-inscripciones | Reintentos (tabla `aviso_confirmacion`) |
| Día de carrera | ms-resultados → ms-carreras y ms-inscripciones (al abrir) | Usa las copias guardadas |

---

## Autoevaluación (respondé en voz alta, después mirá las respuestas)
1. Contá el sistema en 60 segundos.
2. ¿Por qué 4 microservicios y no 3 o 6?
3. ¿Qué pasa si se cae ms-carreras durante la carrera? ¿Y al inscribirse?
4. ¿Para qué sirve el gateway? Nombrá dos funciones.
5. ¿Diferencia entre 400, 409 y 422 con un ejemplo de cada uno?
6. ¿Por qué no usan una sola base con FK entre tablas?
7. ¿Por qué la inscripción guarda el precio si ya está en ms-carreras?

<details><summary>Respuestas</summary>

1. Ver sección 1.
2. Uno por responsabilidad del dominio con datos y reglas propias. Menos mezclaría responsabilidades; más (separar cronometraje de resultados) agregaría comunicación sin una responsabilidad distinta.
3. Durante la carrera, ms-resultados usa la copia del padrón y de los puntos de control: sigue funcionando. Al inscribirse, ms-inscripciones necesita la carrera: responde 503 y no deja nada a medias.
4. Punto de entrada único y ruteo; seguridad centralizada (valida token y rol). El cliente no conoce la topología interna.
5. 400: falta el precio. 409: modificar una carrera publicada. 422: publicar sin categorías.
6. Independencia: cada servicio es dueño de sus datos y evoluciona/falla sin romper al resto. Lo ajeno se pide por API.
7. Historia (si cambia el precio, se mantiene lo que pagó) y no depender de otro servicio después.
</details>
