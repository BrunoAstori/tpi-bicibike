# Alcance funcional del MVP y proceso de negocio principal

**Sistema de Gestión de Carreras de Ciclismo — TPI 2026**

El MVP cubre el ciclo completo de una carrera de ciclismo en calle: el organizador publica la carrera, el ciclista se inscribe y paga, el chip envía las lecturas, el sistema cronometra y calcula la clasificación por categoría, y el administrador publica los resultados oficiales. Las funcionalidades (F), las reglas de negocio (RN) y los pasos del proceso (P) están numerados para relacionarlos entre sí.

---

## 1. Funcionalidades

Prioridad: **Alta** = imprescindible para el proceso principal. **Media** = completa el proceso. **Baja** = se implementa solo si alcanza el tiempo.

| ID | Nombre | Actor | Comportamiento esperado | Resultado observable | Prioridad | Pasos |
|---|---|---|---|---|---|---|
| F01 | Registro y perfil del ciclista | Ciclista | Se auto-registra en Keycloak y completa su perfil: nombre, documento, fecha de nacimiento y género. | Perfil consultable por el propio ciclista. | Alta | P0 |
| F02 | Gestión de circuitos | Organizador | Carga los puntos del recorrido (salida, checkpoints y llegada). El sistema consulta OSRM y guarda el trazado y la distancia. | Circuito con distancia en km y puntos de control. | Alta | P0 |
| F03 | Gestión de carreras, categorías y tandas | Organizador | Crea la carrera (fecha, circuito, precio y tiempo límite), sus categorías (rango de edad y género) y sus tandas (hora de largada), y la publica. | Carrera en estado PUBLICADA. | Alta | P0 |
| F04 | Consulta pública de carreras | Visitante | Lista y detalle de las carreras publicadas, sin token. | Listado con fecha, circuito, distancia, precio y categorías. | Alta | P1 |
| F05 | Inscripción a una carrera | Ciclista | Solicita la inscripción. El sistema valida, asigna categoría y dorsal y la registra pendiente de pago. | Inscripción PENDIENTE_PAGO con categoría, dorsal y vencimiento. | Alta | P1–P3 |
| F06 | Pago con Mercado Pago | Ciclista | El sistema crea la preferencia de pago y devuelve el enlace de checkout; el ciclista paga en Mercado Pago. | Pago PENDIENTE con enlace de pago. | Alta | P4–P5 |
| F07 | Confirmación del pago | Mercado Pago / Sistema | Recibe el webhook, verifica el pago consultando a Mercado Pago y confirma la inscripción. | Pago APROBADO e inscripción CONFIRMADA. | Alta | P6–P7 |
| F08 | Vencimiento de inscripciones impagas | Sistema (tarea programada) | Vence las inscripciones que no se pagaron en plazo y libera el dorsal. | Inscripción VENCIDA. | Alta | P5a |
| F09 | Cancelación de inscripción | Ciclista | Cancela su inscripción antes de la largada; el sistema evalúa si corresponde reembolso. | Inscripción CANCELADA, con o sin reembolso. | Media | P8a |
| F10 | Reembolso por Mercado Pago | Sistema | Solicita a Mercado Pago la devolución total por el mismo medio. | Pago REEMBOLSADO. | Baja | P8b |
| F11 | Recepción de lecturas del chip | Chip | Envía lecturas con id del ciclista, latitud, longitud y hora. El sistema identifica la carrera y clasifica la lectura como salida, checkpoint o llegada. | Lectura registrada (201) o rechazada con el motivo (422). | Alta | P9–P10 |
| F12 | Cálculo y validación del tiempo | Sistema | Calcula el tiempo total y controla checkpoints y velocidad promedio. | Tiempo VALIDADO o EN_REVISION. | Alta | P12 |
| F13 | Cierre del cronometraje y DNF | Sistema / Organizador | Al vencer el tiempo límite (o cuando el organizador cierra el cronometraje) marca DNF y DNS. | Ciclistas sin llegada en DNF; sin lecturas en DNS. | Alta | P11 |
| F14 | Clasificación por categoría | Sistema | Ordena por tiempo y calcula posición, diferencia con el anterior y con el primero. | Clasificación preliminar por categoría. | Alta | P14 |
| F15 | Revisión de tiempos | Administrador | Revisa los tiempos EN_REVISION y los valida, corrige o descarta. | Tiempo VALIDADO o DESCARTADO. | Media | P13 |
| F16 | Publicación de resultados | Administrador | Publica la clasificación oficial de la carrera. | Resultados PUBLICADOS. | Alta | P15 |
| F17 | Consulta pública de resultados | Visitante | Consulta la clasificación publicada por categoría, sin token. | Tabla de posiciones con tiempos, diferencias y DNF. | Alta | P15 |
| F18 | Mis inscripciones | Ciclista | Consulta sus inscripciones con estado, dorsal y pago. | Listado de inscripciones propias. | Media | P3–P8 |
| F19 | Pago manual | Organizador / Administrador | El organizador registra un pago en efectivo o transferencia y el administrador lo valida. | Pago APROBADO de forma manual. | Baja | P6 (alternativa) |
| F20 | Aprobación de cambios de carreras | Administrador | Los cambios en carreras publicadas quedan pendientes hasta que el administrador los aprueba. | Cambio aprobado o rechazado. | Baja | P0 |

### Fuera del alcance

- Frontend o aplicación móvil: el sistema se usa con Swagger, Postman o Bruno.
- Hardware real de los chips: las lecturas se simulan con llamadas a la API.
- Circuitos fuera de calle (campo o senderos): OSRM solo traza por calles.
- Seguimiento en vivo, mapas y posiciones intermedias en tiempo real.
- Notificaciones por correo, SMS o push.
- Reembolsos parciales, descuentos y facturación.
- Rankings acumulados entre carreras o estadísticas históricas.
- Modificación de resultados después de publicados.

---

## 2. Reglas de negocio

Los valores marcados como *configurable* son propuestas y se definen en `application.yml`.

| ID | Condición o disparador | Comportamiento esperado | Posibles rechazos | F |
|---|---|---|---|---|
| RN01 | Solicitud de inscripción | Solo se acepta si la carrera está PUBLICADA y faltan al menos 24 h (*configurable*) para la largada. | 409 carrera no publicada o inscripción cerrada. | F05 |
| RN02 | Solicitud de inscripción | El ciclista debe tener el perfil completo (fecha de nacimiento y género). | 422 perfil incompleto. | F05 |
| RN03 | Solicitud de inscripción | Un ciclista no puede tener dos inscripciones activas (PENDIENTE_PAGO o CONFIRMADA) en la misma carrera. | 409 inscripción duplicada. | F05 |
| RN04 | Inscripción aceptada | La categoría se asigna por género y edad cumplida al 31/12 del año de la carrera (*configurable*). | 422 no hay categoría para el ciclista. | F05 |
| RN05 | Inscripción aceptada | El dorsal es único por carrera y se toma el siguiente libre del rango de la categoría. | 409 rango de dorsales agotado. | F05 |
| RN06 | Pasan 48 h sin pago, o se cierran las inscripciones | La inscripción pasa a VENCIDA y el dorsal se libera. | — | F08 |
| RN07 | Llega un webhook de Mercado Pago | No se confía en el cuerpo del aviso: se consulta el pago a Mercado Pago. El procesamiento es idempotente (un aviso repetido no cambia nada). | Aviso de un pago inexistente: se ignora y se registra. | F07 |
| RN08 | Pago aprobado | Solo una inscripción PENDIENTE_PAGO pasa a CONFIRMADA. Si estaba VENCIDA o CANCELADA no se reactiva y el pago queda para reembolso. | — | F07 |
| RN09 | El ciclista cancela | Se puede cancelar siempre antes de la largada. Si estaba CONFIRMADA y faltan 72 h o más, el reembolso es total; si faltan menos, no hay reembolso. | 409 la carrera ya largó. | F09, F10 |
| RN10 | El organizador crea un circuito | Se exigen salida y llegada (checkpoints opcionales). El trazado y la distancia salen de OSRM. | 422 puntos insuficientes; 502 OSRM no responde o no encuentra ruta: el circuito no se guarda. | F02 |
| RN11 | Llega una lectura | La carrera se infiere de la inscripción CONFIRMADA del ciclista en una carrera de esa fecha. | 422 sin inscripción confirmada para hoy; 409 más de una carrera posible. | F11 |
| RN12 | Llega una lectura | Se asocia al punto de control más cercano dentro de un radio de 50 m (*configurable*). | 422 lectura fuera del circuito. | F11 |
| RN13 | Salida y llegada en el mismo lugar (circuito cerrado) | La primera lectura en ese punto es la salida; una posterior, después de los checkpoints, es la llegada. | — | F11 |
| RN14 | Lectura repetida o fuera de orden | Una lectura repetida del mismo punto se ignora (idempotente). Una lectura fuera de orden se registra y marca el tiempo para revisión. | — | F11, F12 |
| RN15 | Hay lectura de llegada | Tiempo total = hora de llegada − hora de salida. Si falta la salida, se usa la hora oficial de la tanda y el tiempo queda EN_REVISION. | — | F12 |
| RN16 | Tiempo calculado | Velocidad promedio = distancia OSRM / tiempo. Si está fuera de 5–60 km/h (*configurable*) o falta un checkpoint, el tiempo queda EN_REVISION. | — | F12 |
| RN17 | Vence el tiempo límite o el organizador cierra el cronometraje | Inscriptos confirmados con salida y sin llegada: DNF. Sin ninguna lectura: DNS. | 409 cerrar antes de la largada. | F13 |
| RN18 | Cálculo de la clasificación | Por categoría, orden ascendente por tiempo total (empate: misma posición). Diferencia con el anterior y con el primero. DNF al final; DNS no figura. | — | F14 |
| RN19 | Publicación | Solo el administrador publica, y solo si no quedan tiempos EN_REVISION. Lo publicado no se modifica. | 409 hay tiempos en revisión. | F16 |
| RN20 | Cualquier operación | Acceso según rol de Keycloak; el ciclista solo ve y modifica lo propio; las lecturas solo las envía el rol CHIP. | 401 sin token; 403 rol o recurso ajeno. | Todas |

### Estados y transiciones

**Inscripción** (ms-inscripciones)

| Desde | Hacia | Disparador | Regla |
|---|---|---|---|
| — | PENDIENTE_PAGO | Inscripción aceptada | RN01–RN05 |
| PENDIENTE_PAGO | CONFIRMADA | Pago aprobado | RN07, RN08 |
| PENDIENTE_PAGO | VENCIDA | 48 h sin pago o cierre de inscripciones | RN06 |
| PENDIENTE_PAGO | CANCELADA | El ciclista cancela | RN09 |
| CONFIRMADA | CANCELADA | El ciclista cancela antes de la largada | RN09 |

**Pago** (ms-pagos)

| Desde | Hacia | Disparador | Regla |
|---|---|---|---|
| — | PENDIENTE | Se crea la preferencia | F06 |
| PENDIENTE | APROBADO | Mercado Pago confirma el pago | RN07 |
| PENDIENTE | RECHAZADO | Mercado Pago rechaza el pago (el ciclista puede reintentar) | RN07 |
| APROBADO | REEMBOLSADO | Cancelación con 72 h o más, o pago sobre inscripción no activa | RN08, RN09 |

**Tiempo del ciclista** (ms-resultados)

| Desde | Hacia | Disparador | Regla |
|---|---|---|---|
| — | EN_CARRERA | Lectura de salida | RN12, RN13 |
| EN_CARRERA | VALIDADO | Llegada sin inconsistencias | RN15, RN16 |
| EN_CARRERA | EN_REVISION | Llegada con inconsistencias | RN14–RN16 |
| EN_CARRERA | DNF | Cierre del cronometraje sin llegada | RN17 |
| EN_REVISION | VALIDADO | El administrador valida o corrige | F15 |
| EN_REVISION | DESCARTADO | El administrador descarta (figura como DNF) | F15 |

**Carrera** (ms-carreras y ms-resultados)

| Desde | Hacia | Disparador | Regla |
|---|---|---|---|
| — | BORRADOR | El organizador la crea | F03 |
| BORRADOR | PUBLICADA | El organizador la publica | F03 |
| PUBLICADA | CRONOMETRAJE_CERRADO | Vence el tiempo límite o cierre manual | RN17 |
| CRONOMETRAJE_CERRADO | RESULTADOS_PUBLICADOS | El administrador publica | RN19 |

---

## 3. Proceso principal: de la inscripción a la publicación de resultados

**Evento inicial:** un ciclista quiere inscribirse en una carrera publicada.
**Precondición (P0):** el organizador ya creó el circuito con OSRM y publicó la carrera con sus categorías y tandas (F01–F03, RN10).
**Participantes:** ciclista, ms-inscripciones, ms-pagos, Mercado Pago, chip de cronometraje, ms-resultados y administrador.
**Resultado final:** la clasificación oficial por categoría queda publicada y cualquier visitante la puede consultar (F17).

| Paso | Participante | Qué ocurre | F | RN |
|---|---|---|---|---|
| P1 | Ciclista | Consulta las carreras y solicita la inscripción. | F04, F05 | RN20 |
| P2 | ms-inscripciones | Valida carrera, perfil y duplicados; asigna categoría y dorsal. **Decisión:** ¿inscripción válida? Si no, se rechaza y termina. | F05 | RN01–RN05 |
| P3 | ms-inscripciones | Registra la inscripción PENDIENTE_PAGO. | F05 | — |
| P4 | ms-pagos | Crea la preferencia de pago en Mercado Pago. | F06 | — |
| P5 | Ciclista | Paga en el checkout de Mercado Pago. | F06 | — |
| P5a | ms-inscripciones | **Excepción:** si pasan 48 h sin pago, la inscripción vence, se libera el dorsal y termina. | F08 | RN06 |
| P6 | Mercado Pago / ms-pagos | Mercado Pago procesa el pago y envía el webhook; ms-pagos lo verifica consultando el pago. **Decisión:** ¿pago aprobado? Si no, el ciclista puede reintentar (vuelve a P5). | F07 | RN07 |
| P7 | ms-inscripciones | Confirma la inscripción. | F07 | RN08 |
| P8 | ms-inscripciones | Espera lo que ocurra primero: el día de la carrera o una cancelación. | — | — |
| P8a | ms-inscripciones | **Excepción:** el ciclista cancela. **Decisión:** ¿faltan 72 h o más? Si no, termina cancelada sin reembolso. | F09 | RN09 |
| P8b | ms-pagos | Si faltan 72 h o más, reembolsa por Mercado Pago y termina cancelada con reembolso. | F10 | RN09 |
| P9 | Chip | El día de la carrera envía las lecturas de salida, checkpoints y llegada. | F11 | RN20 |
| P10 | ms-resultados | Identifica la carrera y clasifica cada lectura. Las lecturas inválidas se rechazan con 422 sin cortar el proceso del ciclista. | F11 | RN11–RN14 |
| P11 | ms-resultados | **Decisión:** ¿llegada antes del tiempo límite? Si no, marca DNF. | F13 | RN17 |
| P12 | ms-resultados | Calcula el tiempo y valida su plausibilidad. **Decisión:** ¿tiempo consistente? Si sí, queda VALIDADO. | F12 | RN15, RN16 |
| P13 | Administrador | Si no es consistente, revisa el tiempo EN_REVISION y lo valida, corrige o descarta. | F15 | — |
| P14 | ms-resultados | Con todos los tiempos resueltos, calcula la clasificación por categoría. | F14 | RN18 |
| P15 | Administrador | Publica los resultados. El proceso termina con los resultados publicados. | F16, F17 | RN19 |

**Excepciones relevantes:** inscripción rechazada (P2), vencimiento por falta de pago (P5a), pago rechazado con reintento (P6), cancelación con o sin reembolso (P8a–P8b), lectura fuera del circuito o sin inscripción (P10), abandono sin llegada (P11) y tiempo inconsistente (P13). Si ms-inscripciones o ms-carreras no responden, la operación devuelve un error claro (503) y no se registra nada a medias.

### Diagrama del proceso (PlantUML)

![Proceso principal](diagramas/proceso-principal.png)

**Definición editable** (`diagramas/proceso-principal.puml`): se puede editar en cualquier editor de texto y renderizar con PlantUML, con la extensión de PlantUML de VS Code o IntelliJ, o en planttext.com.

```plantuml
@startuml proceso-principal
' Proceso principal: de la inscripción a la publicación de resultados
' Diagrama de actividad con carriles (swimlanes), siguiendo la lógica BPMN:
' inicio/fin = eventos, rombos = gateways exclusivos, carriles = participantes.
' Cada tarea indica entre corchetes el paso (P), la funcionalidad (F) y la regla (RN).

skinparam defaultFontName Arial
skinparam defaultFontSize 12
skinparam shadowing false
skinparam ActivityBackgroundColor #FFFFFF
skinparam ActivityBorderColor #333333
skinparam ActivityDiamondBackgroundColor #FFFFFF
skinparam ActivityDiamondBorderColor #333333
skinparam SwimlaneBorderColor #555555
skinparam SwimlaneTitleFontStyle bold
skinparam ArrowColor #333333
skinparam NoteBackgroundColor #FFFDE7
skinparam NoteBorderColor #C8B900

title Proceso principal: de la inscripción a la publicación de resultados

|Ciclista|
start
note right
  Evento inicial: el ciclista quiere
  inscribirse en una carrera publicada.
  Precondición (P0): circuito trazado
  con OSRM y carrera publicada (F02, F03, RN10)
end note
:P1 · Solicitar inscripción
[F04, F05];

|Sistema · ms-inscripciones|
:P2 · Validar carrera, perfil y duplicados,
asignar categoría y dorsal
[F05, RN01–RN05];
if (¿Inscripción válida?) then (no)
  |Ciclista|
  :Recibe el rechazo (409 / 422);
  stop
else (sí)
  |Sistema · ms-inscripciones|
  :P3 · Registrar inscripción PENDIENTE_PAGO
  [F05];
endif

|Sistema · ms-pagos|
:P4 · Crear preferencia de pago
[F06];

repeat
  |Ciclista|
  :P5 · Pagar en el checkout de Mercado Pago
  [F06];
  |Sistema · ms-inscripciones|
  if (¿Pagó dentro de las 48 h?) then (no)
    :P5a · Marcar VENCIDA y liberar dorsal
    [F08, RN06];
    stop
  else (sí)
  endif
  |Mercado Pago|
  :Procesar el pago y enviar el webhook;
  |Sistema · ms-pagos|
  :P6 · Verificar el pago consultando a Mercado Pago
  [F07, RN07];
repeat while (¿Pago aprobado?) is (no, reintenta) not (sí)

|Sistema · ms-inscripciones|
:P7 · Confirmar inscripción
[F07, RN08];

if (P8 · ¿Qué ocurre primero?) then (el ciclista cancela)
  :P8a · Cancelar inscripción
  [F09, RN09];
  if (¿Faltan 72 h o más?) then (sí)
    |Sistema · ms-pagos|
    :P8b · Reembolsar por Mercado Pago
    [F10];
    stop
  else (no)
    |Sistema · ms-inscripciones|
    :Cancelada sin reembolso;
    stop
  endif
else (llega el día de la carrera)
endif

|Chip de cronometraje|
:P9 · Enviar lecturas: id, latitud, longitud y hora
(salida, checkpoints y llegada) [F11];

|Sistema · ms-resultados|
:P10 · Identificar la carrera y clasificar cada lectura
[F11, RN11–RN14];
note right
  Las lecturas inválidas (sin inscripción
  confirmada o fuera del circuito) se
  rechazan con 422 sin cortar el proceso.
end note

if (P11 · ¿Llegada antes del tiempo límite?) then (no)
  :Marcar DNF
  [F13, RN17];
else (sí)
  :P12 · Calcular el tiempo y validar plausibilidad
  [F12, RN15–RN16];
  if (¿Tiempo consistente?) then (sí)
    :Marcar VALIDADO;
  else (no: EN_REVISION)
    |Administrador|
    :P13 · Revisar el tiempo:
    validar, corregir o descartar [F15];
  endif
endif

|Sistema · ms-resultados|
:P14 · Calcular la clasificación por categoría
[F14, RN18];

|Administrador|
:P15 · Publicar resultados
[F16, RN19];
note right
  Resultado final: clasificación oficial
  publicada; el visitante la consulta (F17).
end note
stop

@enduml
```

**Explicación:** el diagrama es una actividad con un carril por participante, siguiendo la lógica de BPMN. El círculo negro es el evento de inicio y los círculos con borde son los eventos de fin: inscripción rechazada, vencida, cancelada con o sin reembolso, y resultados publicados. Los rectángulos son tareas, con el paso (P), la funcionalidad (F) y la regla (RN) entre corchetes. Los hexágonos son las decisiones (gateways exclusivos). El bucle del pago representa el reintento cuando Mercado Pago rechaza el pago, y la decisión "¿Pagó dentro de las 48 h?" representa el vencimiento. La decisión "¿Qué ocurre primero?" muestra la espera hasta la cancelación o el día de la carrera. Los dos rombos finales unen los caminos del tiempo de cada ciclista (validado, revisado o DNF) antes de calcular la clasificación.

PlantUML no tiene notación BPMN propia. Si los docentes la exigen estricta, en el proyecto también está la versión BPMN 2.0 (`diagramas/proceso-principal.bpmn`), que se abre en demo.bpmn.io.
