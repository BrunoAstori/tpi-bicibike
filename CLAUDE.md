# TPI 2026 — Sistema de Gestión de Carreras de Ciclismo

TPI de Backend de Aplicaciones (UTN FRC). Equipo de 3 personas, nota grupal. En la defensa **cualquier integrante tiene que poder explicar cualquier parte del código**: priorizar código simple, legible y fácil de defender sobre código ingenioso.

## Documentación de referencia (leer antes de implementar cada parte)
@docs/00-decisiones.md
@docs/02-alcance-mvp.md

Según la tarea, leer además:
- Arquitectura y comunicaciones: `docs/03-arquitectura.md`
- Endpoints comprometidos: `docs/04-endpoints.md`
- Modelo de datos por base: `docs/05-datos.md` (diagrama en `docs/diagramas/der.puml`)
- Seguridad y roles: `docs/06-seguridad.md`
- Versiones, configuración y arranque: `docs/07-infraestructura.md`
- Colección de Postman y comprobaciones: `docs/08-pruebas.md`
- Compromiso con la cátedra: `docs/09-compromiso.md` (lo que se corrige: no salirse de esto)

## Stack
- Java 25, Spring Boot 4.1.2 (si no resuelve, 4.1.1), Maven 3.9.
- Spring Web, Spring Data JPA, Bean Validation, Spring Security (resource server JWT), springdoc-openapi.
- Spring Cloud Gateway (BOM Spring Cloud 2025.1.x) solo en `api-gateway`.
- PostgreSQL 18 (una base por microservicio), Keycloak 26.8, Docker Compose v2, ngrok.
- `RestClient` para llamadas entre servicios y a OSRM / Mercado Pago.
- **Spring Boot 4 es una generación nueva** (Framework 7, Security 7, Hibernate 7, Jackson 3). Los apuntes usan Boot 3.5: no copiar dependencias ni configuraciones de los apuntes sin verificar que funcionen con Boot 4. Generar los `pom.xml` con Spring Initializr o verificando en Maven Central.
- Si Spring Cloud rechaza la versión de Boot (verificador de compatibilidad), probar Spring Cloud 2025.1.2 o bajar el gateway a Boot 4.0.x.

## Estructura del monorepo (proyectos Maven separados, sin pom agregador)
```
commons/            JAR común (se instala en .m2): errores, excepciones base, roles de Keycloak
api-gateway/        Spring Cloud Gateway: rutas + Security Filter
ms-carreras/        circuitos (OSRM), carreras, categorías, tandas
ms-inscripciones/   ciclistas e inscripciones (categoría, dorsal, vencimiento, cancelación)
ms-pagos/           Mercado Pago, webhook, pagos manuales, reembolsos
ms-resultados/      lecturas del chip, cronometraje, tiempos, clasificación, publicación
keycloak/           realm-export.json
docs/               especificación (ver arriba) y diagramas
defensa/            guía de estudio y guion de la demo
docker-compose.yml  build.sh  .env.example  README.md
```
Paquete base: `ar.edu.utnfc.backend.<servicio>`.

## Orden de construcción (una etapa por vez; cada una termina funcionando con `docker compose up`)
1. `commons`.
2. `docker-compose.yml` base: bases PostgreSQL + Keycloak con el realm importado.
3. `ms-carreras` (incluye cliente OSRM).
4. `ms-inscripciones`.
5. `ms-pagos` (Mercado Pago sandbox + webhook + ngrok).
6. `ms-resultados` (cronometraje y clasificación).
7. `api-gateway`.
8. Colección de Postman, README y diagramas actualizados.
Primero el proceso central completo; las funcionalidades de prioridad Baja (F10, F19, F20) van al final y solo si sobra tiempo.

## Convenciones de código
- Capas: controller → service → repository. Las reglas de negocio viven en el service, con el identificador de la regla en un comentario (`// RN05: dorsal único por carrera`), para encontrarlas rápido en la defensa.
- DTOs como `record`; las entidades JPA nunca se exponen en la API.
- Validación con Bean Validation. Códigos HTTP: 201 con `Location`, 400, 401, 403, 404, 409, 422, 502, 503.
- Errores con el formato estándar de `commons`; excepciones del dominio extienden las de `commons`.
- Cada servicio accede solo a su base. Datos de otro servicio: por API, con referencias lógicas (sin FK entre bases).
- Llamadas entre servicios con timeout y error claro (503) si el otro no responde. Avisos con reintentos idempotentes.
- Configuración y secretos por variables de entorno (`.env`, no versionado). Parámetros de negocio configurables en `application.yml`.
- Swagger/OpenAPI en cada servicio, coincidente con lo implementado.
- Tests JUnit 5 de las reglas de negocio: inscripción, vencimiento, cancelación, clasificación de lecturas, cálculo de tiempos y posiciones.

## Qué no hacer
- No agregar tecnologías fuera del alcance (colas, caches, PostGIS, etc.) ni más microservicios.
- No compartir bases de datos ni DTOs/entidades de dominio entre servicios (solo `commons`).
- No copiar el código de `commons` en los servicios: se usa como dependencia Maven.
- No implementar nada de "Fuera del alcance" (`docs/02-alcance-mvp.md`).
- Si cambia la arquitectura, actualizar `docs/03-arquitectura.md` y `docs/diagramas/c4-carreras-ciclismo.drawio`.

## Cómo trabajar
- Una tarea por vez, commits chicos, tests en verde antes de cada commit.
- Al terminar cada etapa, explicar en lenguaje simple qué se hizo y dónde está cada cosa, y agregar las clases y endpoints principales a `defensa/mapa-del-codigo.md`.
- Ante una duda de negocio no resuelta en `docs/`, preguntar antes de inventar una regla.
