# Guía de estudio para la defensa

## Cómo es la defensa
- No preguntan código de memoria, pero hay que entenderlo y ubicarse rápido: "mostrame ese endpoint" → encontrar endpoint, service y regla. Para eso sirve `mapa-del-codigo.md` y el comentario `// RNxx` en cada regla.
- Todos tienen que poder responder cualquier pregunta: la nota es grupal.
- Dura al menos 30 minutos: unos 5 minutos de exposición por integrante y después charla libre con el profe.
- Se muestra el sistema con Postman o Swagger y hay que saber levantar todo desde cero con `docker compose` y `docker run`.
- Llevar las imágenes Docker descargadas (la conexión de la facultad es lenta). Si algo no corre, mostrar los comandos.
- La entrega del código es solo un registro; lo que se evalúa es lo que se demuestra y se explica.

## Lo que el documento de la cátedra dice que hay que poder fundamentar
1. Por qué se eligió esta distribución de responsabilidades.
2. Qué reglas de negocio se implementaron y dónde están.
3. Cómo colaboran los microservicios en el proceso principal.
4. Qué papel cumplen las integraciones externas.
5. Cómo se implementaron las restricciones técnicas y de seguridad.
6. Qué dificultades encontraron y qué decisiones tomaron.

## Preguntas probables y respuesta corta

### Problema y alcance
**¿Qué problema resuelven?** La organización de carreras amateur depende de tareas manuales: inscripciones y pagos dispersos, cronometraje a mano y clasificaciones armadas al final con errores. Centralizamos todo y automatizamos el cronometraje.

**¿Cuál es el proceso central?** Inscripción → pago → cronometraje → resultados publicados. Es lo que no se recorta.

**¿Qué dejaron afuera y por qué?** Frontend, hardware real de chips, circuitos de campo, seguimiento en vivo, notificaciones. No aportan al proceso central o dependen de cosas fuera del backend.

### Arquitectura
**¿Por qué estos cuatro microservicios?** Cada uno tiene datos y reglas propias: carreras (definición del evento y circuito), inscripciones (quién corre y en qué categoría), pagos (dinero e integración con Mercado Pago), resultados (cronometraje y clasificación). Se separan por responsabilidad del dominio, no por capas técnicas.

**¿Por qué cronometraje y resultados juntos?** Los tiempos solo existen para producir la clasificación: separarlos generaba un servicio más con mucha comunicación y sin una responsabilidad distinta.

**¿Para qué el API Gateway?** Punto de entrada único: el cliente no conoce la topología interna, centraliza el ruteo y aplica el Security Filter. Los servicios no publican puertos fuera de Docker.

**¿Qué pasa si un servicio se cae?** La operación que lo necesita responde 503 con el formato estándar y no deja datos a medias. ms-resultados guarda copia del padrón y del circuito, así que el día de la carrera sigue funcionando aunque carreras o inscripciones no respondan. Los avisos de pago se reintentan.

**¿Por qué una base por servicio y no una sola?** Independencia: cada servicio es dueño de sus datos, nadie más los toca. Los datos ajenos se piden por API y se guardan referencias lógicas, sin claves foráneas entre bases.

**¿Por qué copian datos (nombre de categoría, precio, padrón)?** Para conservar la historia (si cambia el precio, la inscripción mantiene el que pagó) y para no depender de otro servicio en el momento crítico.

### Reglas de negocio (saber dónde está cada una en el código)
- **Inscripción**: carrera publicada y hasta 24 h antes (RN01), perfil completo (RN02), sin duplicados activos (RN03), categoría por edad al 31/12 y género (RN04), dorsal único dentro del rango de la categoría (RN05).
- **Vencimiento**: 48 h sin pago → VENCIDA y se libera el dorsal (RN06), tarea programada.
- **Pago**: el webhook no se cree, se verifica consultando a Mercado Pago; idempotente (RN07). Solo una inscripción pendiente se confirma (RN08).
- **Cancelación**: siempre antes de la largada; reembolso total solo con 72 h o más (RN09).
- **Lecturas**: carrera inferida de la inscripción confirmada del día (RN11), punto de control más cercano dentro de 50 m (RN12), salida y llegada en el mismo lugar (RN13), repetidas se ignoran (RN14).
- **Tiempo**: llegada − salida (RN15); en revisión si falta un checkpoint o la velocidad está fuera de 5–60 km/h (RN16).
- **DNF/DNS** al cerrar el cronometraje (RN17).
- **Clasificación** por categoría ordenada por tiempo, diferencias con el anterior y el primero, DNF al final (RN18). Ojo: en el PDF de referencia hay un caso donde el orden de carga no coincide con el de tiempos; siempre se ordena por tiempo.
- **Publicación** solo del admin y sin tiempos en revisión (RN19).

### Cronometraje automático
**¿Cómo sabe el sistema si una lectura es salida, checkpoint o llegada?** Compara las coordenadas con los puntos de control del circuito (que salen del trazado de OSRM) y toma el más cercano dentro de 50 m. Si salida y llegada coinciden, la primera es salida y la posterior, después de los checkpoints, es llegada.

**¿Y si el chip manda basura?** Lecturas lejos del circuito o de alguien sin inscripción confirmada se rechazan (422). Repetidas se ignoran. Inconsistencias (checkpoint faltante, velocidad imposible) dejan el tiempo en revisión para el admin.

**¿Por qué el chip no manda el id de carrera?** Es el contrato mínimo de un chip; la carrera se deduce de la inscripción confirmada del ciclista para la fecha.

### Integraciones
**¿Para qué OSRM?** Traza el circuito por calles y da la distancia real. La distancia valida la velocidad (regla de negocio) y los puntos de control sirven para clasificar las lecturas. No es decorativo.

**¿Qué pasa si OSRM no responde?** No se crea el circuito y se devuelve 502 con un mensaje claro. Las carreras ya creadas no dependen de OSRM.

**¿Cómo funciona el pago?** ms-pagos crea una preferencia en Mercado Pago y devuelve el enlace. El ciclista paga; Mercado Pago avisa por webhook a la URL de ngrok, que llega al gateway y a ms-pagos. ms-pagos consulta el pago a Mercado Pago, lo marca aprobado y avisa a ms-inscripciones con reintentos.

**¿Por qué ngrok?** Mercado Pago necesita una URL pública para el webhook y el sistema corre local.

### Seguridad
**¿Cómo se autentican?** Keycloak con OIDC emite un JWT con los roles. El gateway valida firma (JWKS), vigencia y rol por ruta; cada servicio vuelve a validar y controla la propiedad (el ciclista solo ve lo suyo).

**¿Por qué validar dos veces?** Defensa en profundidad: si alguien llegara a un servicio por la red interna, igual necesita un token válido.

**¿Cómo se autentica el chip?** Como cuenta de servicio de Keycloak (client credentials) con el rol CHIP; solo puede enviar lecturas.

**¿401 vs 403?** 401: no hay token o no es válido. 403: el token es válido pero no tiene permiso (rol o recurso ajeno).

### Librería común
**¿Qué tiene commons y por qué?** Formato de error, manejo global de excepciones, excepciones base y conversión de roles de Keycloak. Es lo idéntico en todos los servicios; si cambia, cambia para todos.

**¿Por qué no comparten DTOs o entidades?** Acoplaría los servicios: un cambio en uno obligaría a recompilar el otro.

**¿Cómo se distribuye?** Proyecto Maven aparte; `mvn install` lo deja en `.m2` y los servicios lo declaran en su `pom.xml`.

**¿Por qué el gateway no la usa?** Spring Cloud Gateway es reactivo (WebFlux) y commons está hecha para servicios servlet.

### Despliegue
**¿Cómo levantan todo?** `./build.sh` (instala commons, compila, tests, imágenes) y `docker compose up -d`. Keycloak importa el realm solo. El orden lo manejan los healthchecks.

**¿Dónde están los secretos?** En `.env`, que no se versiona; hay un `.env.example`.

## Dificultades y decisiones (para contar como historia)
- El profe pidió cronometraje automático: eliminamos al cronometrista y diseñamos el chip.
- Juntamos cronometraje y resultados para no inflar el alcance.
- Limitamos a carreras por calles porque OSRM no rutea en campo.
- La regla de inscripción (cierra 24 h antes) choca con probar el cronometraje en vivo: lo resolvimos con datos iniciales de una carrera del día.
- Versiones nuevas (Java 25, Boot 4) con cambios respecto de los apuntes.
- (Agregar acá las que vayan apareciendo al programar.)
