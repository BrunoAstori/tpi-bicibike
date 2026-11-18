# Arquitectura (C4)

Diagramas: `diagramas/c1-contexto.puml`, `diagramas/c2-contenedores.puml` (C4-PlantUML) y `diagramas/c4-carreras-ciclismo.drawio` (versión gráfica, páginas C1 y C2).

## C1 — Contexto

### Sistema
**Sistema de Gestión de Carreras de Ciclismo**: backend que centraliza la organización de carreras en calle. Administra carreras, circuitos, categorías e inscripciones, cobra las inscripciones, recibe las lecturas de los chips para cronometrar automáticamente y calcula y publica la clasificación por categoría.

### Actores
- **Visitante**: sin cuenta; consulta carreras publicadas y resultados oficiales.
- **Ciclista**: completa su perfil, se inscribe, paga y puede cancelar. Corre con un chip.
- **Organizador**: gestiona carreras, circuitos, categorías y tandas; registra pagos manuales.
- **Chip de cronometraje**: dispositivo que envía lecturas (id del ciclista, latitud, longitud y hora) en la salida, los checkpoints y la llegada. Reemplaza al cronometrista. Es teórico: se simula con Swagger/Postman. Se autentica con una cuenta de servicio de Keycloak (rol CHIP).
- **Administrador**: aprueba cambios de carreras, revisa tiempos dudosos, valida pagos manuales y crea las cuentas del staff.
- **Usuarios con cuenta**: agrupa a los actores con rol en Keycloak (todos menos el visitante).

### Sistemas externos
- **Keycloak**: identidad; OIDC y JWT con roles.
- **Mercado Pago** (sandbox): cobros y reembolsos; notifica por webhook.
- **OSRM**: API pública de ruteo; trazado del circuito por calles y su distancia.

### Relaciones
| Origen → Destino | Protocolo | Qué hace |
|---|---|---|
| Visitante → Sistema | HTTPS/JSON | Consulta carreras y resultados publicados, sin token |
| Ciclista → Sistema | HTTPS/JSON | Perfil, inscripción, pago y cancelación, con JWT |
| Organizador → Sistema | HTTPS/JSON | Carreras, circuitos, ciclistas y pagos manuales |
| Chip → Sistema | HTTPS/JSON | Lecturas de salida, checkpoints y llegada |
| Administrador → Sistema | HTTPS/JSON | Aprobaciones, revisión de tiempos y publicación |
| Usuarios con cuenta → Keycloak | OIDC | Inicio de sesión y JWT; el ciclista se auto-registra; el chip usa client credentials |
| Administrador → Keycloak | Consola | Crea las cuentas del staff |
| Sistema → Keycloak | JWKS | Claves públicas para validar la firma de los tokens |
| Sistema → Mercado Pago | HTTPS/JSON | Crea cobros y reembolsos |
| Mercado Pago → Sistema | Webhook HTTPS | Notifica el estado del pago (se verifica consultando a MP) |
| Sistema → OSRM | HTTPS/JSON | Traza el circuito y calcula su distancia |

## C2 — Contenedores

Todo se despliega con Docker Compose. Los microservicios no publican puertos fuera de la red de Docker: se accede solo por el gateway (y a Keycloak para iniciar sesión).

| Contenedor | Tecnología | Responsabilidad |
|---|---|---|
| api-gateway | Spring Cloud Gateway | Punto de entrada único; enruta por ruta; Security Filter (JWT + rol); deja públicas las consultas y el webhook |
| ngrok | ngrok agent | URL pública fija del gateway para el webhook de Mercado Pago |
| ms-carreras | Spring Boot | Circuitos (OSRM, puntos de control), carreras, categorías, tandas, aprobación de cambios |
| ms-inscripciones | Spring Boot | Perfil del ciclista; inscripción con categoría y dorsal; vencimiento 48 h; cancelación con regla de 72 h |
| ms-pagos | Spring Boot | Cobros con Mercado Pago y manuales; webhook; aviso a inscripciones; reembolsos |
| ms-resultados | Spring Boot | Lecturas del chip, cronometraje, tiempos, revisión, clasificación y publicación |
| db-carreras, db-inscripciones, db-pagos, db-resultados | PostgreSQL 18 | Una base por microservicio |
| keycloak + keycloak-db | Keycloak 26.8 + PostgreSQL | Identidad, roles y emisión de JWT |
| commons | JAR Maven (no se despliega) | Formato de error, excepciones base, manejo global de excepciones, roles de Keycloak |

### Rutas del gateway
| Ruta | Destino |
|---|---|
| `/api/carreras/**`, `/api/circuitos/**` | ms-carreras |
| `/api/inscripciones/**`, `/api/ciclistas/**` | ms-inscripciones |
| `/api/pagos/**` (incluye `/api/pagos/webhook`, público) | ms-pagos |
| `/api/resultados/**`, `/api/lecturas/**` | ms-resultados |
| `/docs/<carreras\|inscripciones\|pagos\|resultados>/swagger-ui.html` | Swagger de cada servicio (público; "Try it out" llama por las rutas `/api/**`) |

### Comunicaciones entre servicios
| Origen → Destino | Para qué | Si el destino no responde |
|---|---|---|
| ms-inscripciones → ms-carreras | Carrera, fecha, precio y categorías para validar e inscribir | 503, no se crea la inscripción |
| ms-pagos → ms-inscripciones | Al generar el cobro: consultar la inscripción con el token del ciclista (estado, precio y propiedad) | 503, no se crea el cobro |
| ms-pagos → ms-inscripciones | Avisar pago aprobado (token de servicio de ms-pagos, rol SERVICIO) | Reintentos cada 30 s (marca `aviso_pendiente` en el pago), idempotente |
| ms-resultados → ms-carreras | Circuito, puntos de control, tandas y categorías | Se usa la copia guardada (`punto_control_copia`) |
| ms-resultados → ms-inscripciones | Padrón de inscriptos confirmados | Se usa la copia guardada (`participante`) |
| ms-carreras → OSRM | Trazado y distancia del circuito | 502, el circuito no se guarda |
| ms-pagos → Mercado Pago | Preferencias de cobro y reembolsos | 502/503 con error claro |
| Mercado Pago → ngrok → gateway → ms-pagos | Webhook del estado del pago | MP reintenta el aviso |
