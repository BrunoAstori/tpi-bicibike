# Guion de la demo (unos 30 minutos)

## Antes de la defensa
- [ ] `docker compose pull` y `./build.sh` hechos en las tres notebooks; imágenes guardadas con `docker save` por si falla la red.
- [ ] `.env` completo (Mercado Pago sandbox, ngrok) y probado el día anterior.
- [ ] Colección de Postman importada, entorno "local" seleccionado.
- [ ] Captura o video de un pago exitoso en el sandbox (respaldo de C4).
- [ ] Diagramas abiertos: C1, C2, ER y proceso.
- [ ] Datos iniciales cargados ("Carrera UTN FRC" con fecha del día de la defensa: se calcula con CURRENT_DATE, verificar).
- [ ] Repaso de `guia-de-estudio.md` y `mapa-del-codigo.md` entre los tres.

## Reparto sugerido (unos 5 minutos cada uno, después charla libre)
| Parte | Contenido | Comprobaciones |
|---|---|---|
| 1. Problema y arquitectura | Problema, proceso central, C1 y C2, por qué estos microservicios, gateway y seguridad | C1 (levantar desde cero), C7 (401/403) |
| 2. Inscripción y pago | ms-carreras con OSRM, ms-inscripciones (reglas RN01–RN06), ms-pagos y Mercado Pago | C2, C3, C4 |
| 3. Cronometraje y resultados | ms-resultados: lecturas, tiempos, revisión, clasificación, publicación; commons y persistencia | C5, C6 |

Cada uno tiene que poder explicar también las partes de los otros: rotar el repaso.

## Secuencia de la demo
1. `docker compose up -d` y `docker compose ps` (todo healthy). Si ya está levantado, mostrar los comandos y el estado.
2. Postman 00: tokens.
3. Postman 01: circuito con OSRM (mostrar la distancia), carrera publicada, consulta pública sin token.
4. Postman 02: inscripción (categoría y dorsal), inscripción duplicada → 409, enlace de pago, pago en sandbox, inscripción CONFIRMADA.
5. Postman 03: lecturas en la "Carrera UTN FRC" (completo, sin checkpoint, solo salida, una lejana → 422) y cierre del cronometraje.
6. Postman 04: publicar → 409, validar el tiempo en revisión, publicar → 200, resultados públicos.
7. Postman 07: sin token → 401, ciclista envía lectura → 403, inscripción ajena → 403.
8. Si piden ver código: abrir el endpoint, ir al service y mostrar el comentario `// RNxx` de la regla.

## Si algo falla
| Falla | Qué hacer |
|---|---|
| Mercado Pago o ngrok no responden | Mostrar la evidencia del pago previo y la inscripción confirmada en la base |
| OSRM no responde | Usar el circuito ya creado en los datos iniciales; explicar el 502 controlado |
| Un contenedor no levanta | `docker compose logs <servicio>`; explicar la causa; seguir con lo demás |
| Sin Internet | Mostrar comandos, logs y colección ejecutada previamente |
