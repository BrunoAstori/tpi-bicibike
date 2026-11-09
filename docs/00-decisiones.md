# Decisiones tomadas

Registro de las decisiones de diseño, con su motivo. Si alguna cambia, se actualiza acá y en el documento afectado.

| # | Decisión | Motivo |
|---|---|---|
| D01 | Dominio: gestión de carreras de ciclismo en calle, de la inscripción a la publicación de resultados. | Problema real con reglas de negocio ricas (categorías, dorsales, pagos, cronometraje, clasificación). Referencia: `docs/referencias/clasificacion-desafio-fray-2023.pdf`. |
| D02 | Cronometraje automático con chips; se elimina el rol cronometrista. | Pedido de la cátedra. El chip es teórico: se simula con Swagger/Postman. |
| D03 | Lectura del chip = `{ idCiclista, latitud, longitud, hora }`, sin id de carrera. | Contrato mínimo de un chip. La carrera se infiere de la inscripción confirmada del ciclista para la carrera del día. |
| D04 | Cronometraje y resultados en el mismo microservicio (`ms-resultados`). | Separarlos alargaba el trabajo sin aportar una responsabilidad distinta defendible. |
| D05 | Cuatro microservicios: ms-carreras, ms-inscripciones, ms-pagos, ms-resultados. | Cada uno tiene datos y reglas propias; colaboran en el proceso central. |
| D06 | OSRM traza el circuito y calcula la distancia; solo carreras por calles. | OSRM solo rutea sobre caminos mapeados; los circuitos de campo no funcionarían. La distancia se usa para validar velocidades. |
| D07 | Mercado Pago sandbox con webhook vía ngrok; el webhook se verifica consultando a Mercado Pago. | Integración de pago real; el webhook es público, así que no se confía en su contenido. |
| D08 | Seguridad en dos niveles: el gateway y cada microservicio validan el JWT. Los servicios no publican puertos fuera de Docker. | Defensa en profundidad; la zona de confianza es la red interna. |
| D09 | Roles de Keycloak: CICLISTA, ORGANIZADOR, ADMIN, CHIP (client credentials) y SERVICIO (llamadas internas). | Cada actor del C1 tiene permisos distintos; el chip y los servicios no son personas. |
| D10 | Una base PostgreSQL por microservicio, sin FK entre bases; referencias lógicas y copias de datos en el momento de uso. | Independencia de los servicios; el día de la carrera ms-resultados funciona aunque otros no respondan. |
| D11 | Librería `commons` (JAR Maven, instalada en .m2): formato de error, manejo global de excepciones, excepciones base, conversión de roles de Keycloak. No la usa el gateway (WebFlux). | Requisito del TPI; solo se comparte lo idéntico en todos los servicios, nunca modelos de dominio. |
| D12 | Monorepo con proyectos Maven separados; `build.sh` instala commons, empaqueta y hace `docker compose build`; los Dockerfile solo copian el JAR. | Simple de explicar y build de imágenes rápido. |
| D13 | Inscripción: vence a las 48 h sin pago; se puede cancelar siempre antes de la largada; reembolso total solo si faltan 72 h o más. | Reglas acordadas por el equipo. |
| D14 | Revisión del administrador para tiempos inconsistentes (EN_REVISION); los consistentes se validan solos. | Evita publicar un tiempo dudoso por una falla del chip. **Pendiente de confirmar**: la alternativa es resolverlos automáticamente. |
| D15 | Demo con APIs reales (Mercado Pago, OSRM, ngrok); si fallan en la expo, se muestran comandos y evidencia previa. | Decisión del equipo. Las imágenes Docker se llevan descargadas. |
| D16 | Recortables si falta tiempo: reembolso automático (F10), pago manual (F19), aprobación de cambios de carreras (F20). | El proceso central no se recorta. |
| D17 | Java 25 y Spring Boot 4.1.2. | Versiones actuales elegidas por el equipo (los apuntes usan 21 / 3.5). |
| D18 | Datos iniciales con una "Carrera de hoy" con inscriptos confirmados. | Las inscripciones cierran 24 h antes y las lecturas solo valen el día de la carrera: sin esto no se puede probar el cronometraje en vivo. |

## Parámetros configurables (valores propuestos)
| Parámetro | Valor | Regla |
|---|---|---|
| Cierre de inscripciones antes de la largada | 24 h | RN01 |
| Edad para la categoría | cumplida al 31/12 del año de la carrera | RN04 |
| Vencimiento del pago | 48 h | RN06 |
| Anticipación mínima para reembolso | 72 h | RN09 |
| Radio de coincidencia con un punto de control | 50 m | RN12 |
| Velocidad promedio válida | 5 a 60 km/h | RN16 |

## Pendiente de definir
- Rangos de edad y género de cada categoría (tomar como base las categorías de la clasificación de referencia).
- Confirmar D14 (revisión del administrador vs. resolución automática).
- Dónde se aloja el repositorio (GitLab de la cátedra u otro): consultar con el docente.
