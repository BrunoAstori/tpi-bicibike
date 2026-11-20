# Compromiso con la cátedra

Este documento es la base de la validación y de los criterios específicos de corrección. **No comprometer ni implementar más de lo que dice acá sin antes completar lo comprometido.**

## Proceso central que quedará funcionando
1. El organizador crea el circuito trazado con OSRM y publica la carrera con categorías y tandas.
2. El ciclista se inscribe y recibe categoría y dorsal.
3. Paga con Mercado Pago (sandbox) y la inscripción se confirma por webhook.
4. El día de la carrera el chip envía lecturas (id, coordenadas y hora) y el sistema cronometra automáticamente, sin cronometrista.
5. El sistema calcula tiempos y clasificación por categoría y marca los casos inconsistentes.
6. El administrador revisa los casos inconsistentes y publica los resultados oficiales, consultables por cualquier visitante.

Todo se despliega desde cero con Docker Compose y se verifica con la colección de Postman.

## Funcionalidades
- **Comprometidas (prioridad alta)**: F01, F02, F03, F04, F05, F06, F07, F08, F11, F12, F13, F14, F16, F17.
- **Comprometidas (prioridad media)**: F09 cancelación con regla de 72 h, F15 revisión de tiempos, F18 mis inscripciones.
- **Opcionales, no comprometidas**: F10 reembolso automático (sin él, la cancelación registra si corresponde reembolso pero no lo ejecuta), F19 pago manual, F20 aprobación de cambios de carreras.

Requisitos técnicos: 4 microservicios Spring Boot con base PostgreSQL propia, API Gateway con Security Filter, Keycloak con roles, librería commons como JAR Maven, APIs documentadas con OpenAPI, despliegue con Docker Compose, colección de Postman con escenarios positivos y negativos.

## Integraciones
- **OSRM**: trazado y distancia del circuito; la distancia valida la velocidad y los puntos de control clasifican las lecturas.
- **Mercado Pago (sandbox)**: cobro; webhook vía ngrok verificado consultando a MP.
- **Keycloak**: OIDC y JWT con roles, validados en el gateway y en cada servicio.
- **Entre servicios**: inscripciones → carreras y pagos; pagos → inscripciones (con reintentos); resultados → carreras e inscripciones.

## Desafíos
- Cronometraje automático con lecturas mínimas: identificar carrera y punto de control; tratar repetidas, fuera de orden y lejanas; detectar inconsistencias.
- Consistencia sin base compartida: referencias lógicas, copias, avisos idempotentes con reintentos, errores claros si otro servicio no responde.
- Pagos confiables: webhook verificado, sin doble confirmación, estados coherentes ante vencimientos y cancelaciones.
- Seguridad en dos niveles con control de rol y de propiedad.
- Estados y transiciones explícitos (inscripción, pago, tiempo, carrera).
- Clasificación con formato de carrera real.
- Versiones recientes (Java 25, Spring Boot 4) y despliegue reproducible.

## Exclusiones expresas
Frontend o app; hardware real de chips; circuitos fuera de calle; seguimiento en vivo y mapas; notificaciones; reembolsos parciales, descuentos y facturación; rankings entre carreras; modificar resultados publicados.

## Riesgos y dependencias
| Riesgo | Mitigación |
|---|---|
| Tiempo disponible | Proceso central primero; opcionales al final |
| Compatibilidad de Boot 4 con Spring Cloud Gateway y springdoc | Verificar al crear los proyectos; bajar a la última versión compatible si hace falta |
| Mercado Pago sandbox (credenciales, Internet, ngrok, paso manual) | Probar antes; llevar evidencia de un pago exitoso |
| OSRM público sin garantía | Error claro (502); circuitos de la demo creados de antemano |
| Conexión de la facultad | Imágenes descargadas; comandos y evidencia de respaldo |
| Parámetros de negocio a confirmar | Configurables sin cambiar código |
| Simulación del chip el día de la carrera | Datos iniciales con "Carrera UTN FRC" |
