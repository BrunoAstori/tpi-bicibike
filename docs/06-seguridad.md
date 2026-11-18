# Seguridad

## Autenticación
- **Keycloak** como Identity Provider, con OpenID Connect y JWT firmados (RS256). Corre en Docker Compose e importa al iniciar el realm `carreras` (`keycloak/realm-export.json`) con roles, clientes y usuarios de prueba.
- **Usuarios**: el ciclista se auto-registra; las cuentas del staff las crea el administrador desde la consola. El token de acceso dura 5 minutos y lleva los roles en el claim `realm_access`.
- **Chip**: cliente confidencial `chip-cronometraje`, grant `client_credentials`, rol CHIP.
- **Servicios**: cada microservicio usa su propio cliente confidencial (`client_credentials`, rol SERVICIO) para invocar endpoints internos de otro: `ms-carreras`, `ms-inscripciones`, `ms-pagos` y `ms-resultados`.
- **Cliente para pruebas**: `carreras-api`, con "Direct access grants" habilitado (grant `password`) solo para obtener tokens desde Postman.
- **Validación en dos niveles**:
  - API Gateway (Spring Security sobre WebFlux): firma del JWT con JWKS, vigencia y rol requerido por ruta.
  - Cada microservicio (resource server): vuelve a validar el token y aplica las reglas finas por endpoint y la verificación de propiedad.
- La conversión de roles de Keycloak a autoridades `ROLE_*` está en `commons` (microservicios). El gateway la configura por separado.

## Roles y permisos
| Rol | Puede |
|---|---|
| Visitante (sin token) | Consultar carreras, categorías, tandas y resultados publicados |
| CICLISTA | Perfil propio, inscribirse, ver sus inscripciones, pagos y resultados, cancelar sus inscripciones (solo lo propio: `sub` del token = dueño) |
| ORGANIZADOR | Circuitos, carreras, categorías y tandas; publicar carreras; consultar ciclistas e inscripciones; registrar pagos manuales; cerrar el cronometraje |
| ADMIN | Consultas del organizador; aprobar cambios de carreras; validar pagos manuales; revisar tiempos; publicar resultados |
| CHIP | Solo `POST /api/lecturas` |
| SERVICIO | Solo endpoints internos (confirmar inscripción, padrón, generar cobro, reembolso) |

## Recursos protegidos
- **Públicos**: `GET /api/carreras/**`, `GET /api/resultados/carreras/**` (solo publicados) y `POST /api/pagos/webhook` (se verifica consultando a Mercado Pago).
- **Por rol**: el resto, según `docs/04-endpoints.md`.
- **Por rol y propiedad**: perfil, inscripciones, pagos y resultados del ciclista.
- **Internos**: los endpoints de rol SERVICIO rechazan tokens de usuario aunque lleguen por el gateway.

## Accesos no autorizados
- **401**: sin token, firma inválida o token vencido (encabezado `WWW-Authenticate: Bearer`).
- **403**: rol insuficiente o recurso de otro ciclista.
- Respuesta con el formato estándar de `commons`; no se ejecuta ni modifica nada; el intento queda en el log.
- **Quién escribe la respuesta** (D20): los 401 y 403 que Spring Security corta en sus filtros no llegan al `@RestControllerAdvice`, así que los escribe `SeguridadErrorHandler` (`commons`, implementa `AuthenticationEntryPoint` y `AccessDeniedHandler`). Los 403 de `@PreAuthorize` sí se lanzan dentro del controller y los traduce `GlobalExceptionHandler`, con el mismo cuerpo.
- **Cómo se engancha**: `commons` registra el bean por autoconfiguración y cada microservicio lo pasa en su `SecurityFilterChain`, en dos lugares (el ejemplo completo está en el comentario de la clase):

```java
.oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
        .authenticationEntryPoint(errores))     // token vencido o inválido
.exceptionHandling(e -> e
        .authenticationEntryPoint(errores)      // sin token
        .accessDeniedHandler(errores))          // rol insuficiente
```

- **Gateway**: no usa `commons` (WebFlux, D11). Sus 401 y 403 se escriben con el mismo formato en `api-gateway/.../SeguridadConfig.error`, y la conversión de roles de Keycloak está repetida ahí (`rolesDeKeycloak`). El gateway rechaza también los endpoints internos con token de usuario (403).

## Cómo comprobarlo
Usuarios de prueba: ciclista1, ciclista2, ciclista3, organizador1, admin1, más el cliente chip-cronometraje. Gateway `http://localhost:8080`, Keycloak `http://localhost:8180`.

Token de usuario: `POST {{keycloakUrl}}/realms/carreras/protocol/openid-connect/token` con `grant_type=password`, `client_id=carreras-api`, `username`, `password`.
Token del chip: mismo endpoint con `grant_type=client_credentials`, `client_id=chip-cronometraje`, `client_secret`.

| Caso | Resultado |
|---|---|
| `GET /api/carreras` sin token | 200 |
| `POST /api/inscripciones` con token de ciclista1 | 201 |
| `POST /api/inscripciones` sin token | 401 |
| `POST /api/lecturas` con token de ciclista1 / con token del chip | 403 / 201 |
| `GET /api/inscripciones/{id de ciclista2}` con token de ciclista1 | 403 |
| `PATCH /api/resultados/carreras/{id}/publicacion` con organizador1 / con admin1 | 403 / 200 |
| Solicitud protegida con token vencido (más de 5 minutos) | 401 |
