# Visión de la solución y problema

## Solución propuesta

Desarrollaremos un backend de microservicios para la gestión integral de carreras de ciclismo en calle, desde la inscripción de los ciclistas hasta la publicación de resultados oficiales.

Está destinado a organizadores de carreras, que suelen resolver inscripciones, cobros y cronometraje de forma manual; a los ciclistas, que se registran, se inscriben, pagan y consultan sus resultados; y a los administradores, que aprueban los tiempos dudosos. Cualquier persona puede consultar carreras y resultados publicados sin tener cuenta.

Su principal aporte es automatizar el proceso completo y prescindir del cronometrista: cada ciclista lleva un chip que envía lecturas con su identificador, coordenadas y hora. El sistema reconoce si corresponden a la salida, a un punto de control o a la llegada comparándolas con el circuito, que se traza sobre las calles mediante OSRM. Calcula el tiempo de cada ciclista y marca para revisión los casos sospechosos, como un punto de control omitido o una velocidad imposible. Además integra el cobro de inscripciones con Mercado Pago, con vencimiento a las 48 horas y reembolso total si se cancela con más de 72 horas de anticipación.

El resultado concreto es la clasificación oficial de cada carrera por categoría: posición, tiempo total, diferencia con el anterior y con el primero, y abandonos (DNF), publicada tras la aprobación del administrador. La solución se compone de cuatro microservicios Spring Boot (carreras, inscripciones, pagos y resultados) detrás de un API Gateway, con autenticación y roles mediante Keycloak, y se despliega completa con Docker Compose.

## Problema

### Problema actual
En las carreras de ciclismo amateur y regionales, la organización depende en gran parte de tareas manuales y de herramientas sueltas. Las inscripciones se reciben por formularios o mensajes, los pagos se controlan a mano y los tiempos los toma un cronometrista en la línea de llegada. Con esos datos se arman después las clasificaciones por categoría. En una carrera con cientos de participantes, varias tandas de largada y muchas categorías, como el Desafío Fray que tomamos de referencia, ese proceso es lento y propenso a errores.

### Causas y dificultades principales
- La información está dispersa: inscripciones, pagos y tiempos se registran por separado y hay que cruzarlos a mano.
- El cronometraje manual depende de una persona y de su precisión, y es difícil de verificar después.
- El cálculo de posiciones y diferencias por categoría se hace al final, con riesgo de errores de orden o de transcripción.
- No hay un control claro de los pagos pendientes, los vencimientos ni las cancelaciones.
- Los resultados tardan en publicarse y los ciclistas no tienen un lugar único donde consultarlos.

### A quiénes afecta
A los organizadores, que cargan con el trabajo administrativo y los reclamos; a los ciclistas, que esperan resultados confiables y rápidos y necesitan saber el estado de su inscripción y su pago; y al público que sigue la competencia.

### Actores que intervienen
Ciclistas, organizadores, administradores, visitantes y sistemas externos (plataforma de pagos y servicio de mapas que define el recorrido).

### Por qué es pertinente resolverlo con el sistema propuesto
El problema es de coordinación y de confiabilidad de la información, no solo de carga de datos. Un sistema que centralice inscripciones, pagos, cronometraje y resultados permite aplicar las mismas reglas a todos, detectar inconsistencias y reducir la dependencia de tareas manuales en el momento más crítico de la carrera.

### Problema vs. solución técnica
El problema es organizativo: información dispersa, tiempos difíciles de verificar y resultados lentos y propensos a errores. La solución técnica (microservicios, cronometraje por chips, integración de pagos y trazado de circuitos) es una forma de abordarlo; el problema existiría igual sin esta tecnología.
