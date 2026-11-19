# Preguntas para repasar (pendientes de responder)

Preguntas que planteó Claude Code al terminar cada etapa. Están anotadas para verlas más adelante; cuando se respondan, pasan a `guia-de-estudio.md`.

## Etapa 2 — Docker Compose (anotadas el 11/11)
1. Diferencia entre `depends_on` solo y `depends_on` con `condition: service_healthy`.
2. Qué es un healthcheck y por qué el de Keycloak usa bash y no curl.
3. Volumen vs. contenedor: qué se pierde con `down` y qué con `down -v`.
4. Por qué cada microservicio tiene su propia base (D10) y no comparten una.
5. Qué hacen el ancla `&postgres` y el merge `<<:`.
6. Cómo llegan los valores de `.env` al contenedor y por qué `.env` no está en git.
7. `ports` vs. red interna: quién puede entrar a qué. Por qué las bases solo escuchan en 127.0.0.1 y por qué después se cierran.

## Etapa 2 — Keycloak / OAuth2 / JWT (lo más importante: se usa en todo el resto del TPI)
1. Qué es un realm, un cliente, un rol y un usuario.
2. Los dos flujos que usamos: password grant (personas) y client credentials (chip y servicios). Por qué el chip no tiene usuario y contraseña.
3. Cliente público vs. confidencial.
4. Partes de un JWT: header, payload y firma. Dónde están los roles (`realm_access.roles`) y cómo los convierte `KeycloakRolesConverter` de commons a `ROLE_*`.
5. Qué es el issuer y por qué fijamos `KC_HOSTNAME`.
6. Cómo valida un servicio el token sin llamar a Keycloak cada vez: descarga las claves públicas (JWKS) y verifica firma y vencimiento.
7. Por qué el token dura 5 minutos.