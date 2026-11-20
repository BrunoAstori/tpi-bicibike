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
| D14 | Revisión del administrador para tiempos inconsistentes (EN_REVISION): el admin los valida, corrige o descarta (DNF) con `/validacion`, `/correccion` y `/descarte` (F15); los consistentes se validan solos. No se publica con tiempos en revisión (RN19). **Confirmada.** | Evita publicar un tiempo dudoso o descalificar a alguien por una falla del chip; la decisión final queda en una persona. |
| D15 | Demo con APIs reales (Mercado Pago, OSRM, ngrok); si fallan en la expo, se muestran comandos y evidencia previa. | Decisión del equipo. Las imágenes Docker se llevan descargadas. |
| D16 | Recortables si falta tiempo: reembolso automático (F10), pago manual (F19), aprobación de cambios de carreras (F20). | El proceso central no se recorta. |
| D17 | Java 25 y Spring Boot 4.1.2. | Versiones actuales elegidas por el equipo (los apuntes usan 21 / 3.5). |
| D18 | Datos iniciales con una carrera con fecha de hoy ("Carrera UTN FRC", circuito "Ciudad Universitaria") con inscriptos confirmados (Tano, Franco y Diego). | Las inscripciones cierran 24 h antes y las lecturas solo valen el día de la carrera: sin esto no se puede probar el cronometraje en vivo. |
| D19 | Patrón de diseño State para el ciclo de vida de la inscripción (ms-inscripciones), implementado con un enum `EstadoInscripcion` con comportamiento: `confirmar`, `vencer` y `cancelar` devuelven el nuevo estado o lanzan `ConflictoException`. No se aplican otros patrones (Adapter, Strategy, Observer) por tiempo y complejidad. | Recomendación de la cátedra de aplicar un patrón. Centraliza en un solo lugar las transiciones permitidas (RN06, RN08, RN09) en vez de condicionales repartidos en el service. Enum en lugar de una clase por estado porque los estados no guardan datos propios y JPA lo persiste directo como texto. |
| D20 | `commons` incluye además: `AuthenticationEntryPoint` (401) y `AccessDeniedHandler` (403) con el formato estándar, `ServicioExternoException` (502, para OSRM y Mercado Pago) y un handler general de `Exception` (500, mensaje genérico, detalle solo en el log). | Detectado al terminar la etapa 1: los 401/403 de Spring Security no pasan por el `@RestControllerAdvice` y salían con cuerpo vacío; los 500 salían con el formato por defecto de Spring. Se ponen en commons porque son idénticos en los 4 servicios. |
| D21 | Categorías de los datos iniciales tomadas de la clasificación de referencia (Desafío Fray 2023), solo las competitivas, con edad al 31/12 y rango de dorsales (tabla abajo). Se dejan afuera Promocionales, Participativa y Menores. | Las categorías son por carrera (las carga el organizador); esta tabla es la del seed y la de la demo. Promocionales y Participativa se superponen en edad con las competitivas y RN04 asigna solo por edad y género. El PDF no trae las edades: se usan los rangos habituales de las federaciones. |
| D22 | ms-carreras rechaza (422) una categoría cuyo rango de edad se superpone con otra del mismo género en la misma carrera. | Si dos categorías cubren la misma edad y género, RN04 no puede elegir una sola. |
| D23 | El repositorio se aloja en GitLab. | Indicación de la cátedra. |

## Parámetros configurables (valores propuestos)
| Parámetro | Valor | Regla |
|---|---|---|
| Cierre de inscripciones antes de la largada | 24 h | RN01 |
| Edad para la categoría | cumplida al 31/12 del año de la carrera | RN04 |
| Vencimiento del pago | 48 h | RN06 |
| Anticipación mínima para reembolso | 72 h | RN09 |
| Radio de coincidencia con un punto de control | 50 m | RN12 |
| Velocidad promedio válida | 5 a 60 km/h | RN16 |

## Categorías de los datos iniciales (D21)
| Categoría | Género | Edad al 31/12 | Dorsales |
|---|---|---|---|
| Cadetes | M | 15–16 | 600–649 |
| Junior | M | 17–18 | 500–549 |
| Elite / Sub23 | M | 19–29 | 1–99 |
| Master A1 | M | 30–34 | 100–149 |
| Master A2 | M | 35–39 | 200–249 |
| Master B1 | M | 40–44 | 300–349 |
| Master B2 | M | 45–49 | 350–399 |
| Master C1 | M | 50–54 | 400–449 |
| Master C2 | M | 55–59 | 450–499 |
| Master D | M | 60+ | 900–949 |
| Damas Elite | F | 15–34 | 1000–1029 |
| Damas Master A | F | 35–44 | 1030–1049 |
| Damas Master B | F | 45+ | 1050–1069 |

Menores de 15 no pueden inscribirse (no hay categoría que los cubra → 422 por RN04).

## Pendiente de definir
- Nada por ahora.
