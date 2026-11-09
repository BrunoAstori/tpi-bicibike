# Commons: qué hace cada clase

`commons` es una librería (JAR Maven) que usan los cuatro microservicios. Tiene solo lo que es idéntico en todos: el formato de error, las excepciones base y la conversión de roles de Keycloak. No la usa el gateway, porque es WebFlux (D11).

Versiones: Spring Boot 4.1.2 y Java 25.

## Clases

Todas están en `commons/src/main/java/ar/edu/utnfc/backend/commons/`.

| Clase | Qué hace | Por qué está en commons |
|---|---|---|
| `error/ErrorResponse` | Define la forma de todo error: fecha, status, código, mensaje, ruta y errores por campo. | El cliente recibe los errores igual, venga de donde venga. |
| `error/GlobalExceptionHandler` | Atrapa las excepciones que salen de los controllers y las convierte en un `ErrorResponse` con el status correcto. | Sin esto, cada servicio repetiría la misma traducción. |
| `excepciones/RecursoNoEncontradoException` | Significa 404. | Los servicios extienden estas cuatro; por ejemplo, una `InscripcionDuplicadaException` extendería `ConflictoException`. |
| `excepciones/ConflictoException` | Significa 409. | Ídem. |
| `excepciones/ReglaDeNegocioException` | Significa 422. | Ídem. |
| `excepciones/ServicioNoDisponibleException` | Significa 503: no responde **otro microservicio nuestro**. Puede guardar la causa original, que queda en el log. | Todos llaman a otros servicios y necesitan el mismo error. |
| `excepciones/ServicioExternoException` | Significa 502: falló **una API de afuera**, como OSRM (RN10) o Mercado Pago. También puede guardar la causa. | La usan `ms-carreras` y `ms-pagos`, con el mismo formato. |
| `seguridad/SeguridadErrorHandler` | Escribe en formato estándar los 401 y 403 que Spring Security corta en sus filtros, antes de llegar a los controllers. | Es igual en los cuatro servicios (D20). |
| `seguridad/KeycloakRolesConverter` | Lee `realm_access.roles` del token y convierte `ADMIN` en `ROLE_ADMIN`, que es lo que entiende Spring. | Todos reciben el mismo token de Keycloak. |
| `seguridad/Roles` | Tiene los cinco nombres de roles como constantes: CICLISTA, ORGANIZADOR, ADMIN, CHIP y SERVICIO. | Evita errores de tipeo en cada servicio. |
| `CommonsAutoConfiguration` | Registra los dos handlers y el convertidor sin que el servicio haga nada. | Alcanza con agregar la dependencia. |

## Qué devuelve el handler

| Qué pasó | Excepción | Status | `codigo` |
|---|---|---|---|
| No existe el recurso | `RecursoNoEncontradoException` | 404 | `RECURSO_NO_ENCONTRADO` |
| Conflicto con el estado actual | `ConflictoException` | 409 | `CONFLICTO` |
| Se incumple una regla de negocio | `ReglaDeNegocioException` | 422 | `REGLA_DE_NEGOCIO` |
| Falló una API externa | `ServicioExternoException` | 502 | `SERVICIO_EXTERNO` |
| Otro microservicio no responde | `ServicioNoDisponibleException` | 503 | `SERVICIO_NO_DISPONIBLE` |
| Falla un `@Valid` sobre el cuerpo | `MethodArgumentNotValidException` | 400 | `VALIDACION` |
| Falla una restricción en un parámetro, como `@RequestParam @Min(1)` | `HandlerMethodValidationException` | 400 | `VALIDACION` |
| Valor de tipo incorrecto, como `/carreras/abc` con id numérico | `MethodArgumentTypeMismatchException` | 400 | `VALIDACION` |
| El cuerpo falta o no es JSON válido | `HttpMessageNotReadableException` | 400 | `JSON_INVALIDO` |
| Usuario con token pero sin permiso | `AccessDeniedException` | 403 | `ACCESO_DENEGADO` |
| Error propio de Spring, como ruta inexistente o método no permitido | Las que implementan `org.springframework.web.ErrorResponse` | El que traen (404, 405...) | Nombre del status, como `METHOD_NOT_ALLOWED` |
| Cualquier otra cosa | `Exception` | 500 | `ERROR_INTERNO` |

Si el acceso se deniega a alguien **sin token**, el handler relanza la excepción para que Spring Security responda 401. Si no lo hiciera, respondería 403, que es incorrecto en ese caso.

En un 500 el cliente recibe solo "Ocurrió un error inesperado". El detalle completo, con el stack trace, va únicamente al log. Los errores propios de Spring conservan su status, porque si no una ruta inexistente daría 500; su mensaje es el que trae Spring, en inglés.

## 401 y 403: dos caminos

Spring Security puede cortar el pedido en dos momentos, y cada uno lo responde una clase distinta, con el mismo cuerpo:

| Dónde se corta | Ejemplo | Quién responde |
|---|---|---|
| En los filtros, antes del controller | Sin token, token vencido, regla `requestMatchers` | `SeguridadErrorHandler` |
| Dentro del controller | `@PreAuthorize` | `GlobalExceptionHandler` |

| Status | `codigo` | `mensaje` |
|---|---|---|
| 401 | `NO_AUTENTICADO` | Se requiere un token válido (además, encabezado `WWW-Authenticate: Bearer`) |
| 403 | `ACCESO_DENEGADO` | No tiene permiso para realizar esta operación |

El gateway no usa commons (D11), así que sus 401 y 403 se configuran aparte en la etapa 7.

Ejemplo de respuesta:

```json
{
  "timestamp": "2026-11-09T19:58:36.369374200Z",
  "status": 409,
  "codigo": "CONFLICTO",
  "mensaje": "duplicada",
  "path": "/publico/conflicto",
  "errores": {}
}
```

## Cómo se registra sola

El archivo `commons/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` nombra a `CommonsAutoConfiguration`. Spring Boot lee ese archivo en cada JAR del classpath, así que el servicio no necesita escanear el paquete de commons ni configurar nada.

Spring Security toma solo el bean `JwtAuthenticationConverter`, y así aplica los roles de Keycloak al validar el token.

`SeguridadErrorHandler` también queda registrado, pero Spring Security **no lo usa si no se lo indican**. Cada servicio tiene que engancharlo en su `SecurityFilterChain`:

```java
@Bean
SecurityFilterChain seguridad(HttpSecurity http, SeguridadErrorHandler errores) throws Exception {
    http.authorizeHttpRequests(...)
        .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                .authenticationEntryPoint(errores))       // token vencido o inválido
        .exceptionHandling(e -> e
                .authenticationEntryPoint(errores)        // sin token
                .accessDeniedHandler(errores));           // rol insuficiente
    return http.build();
}
```

## Dependencias `provided`

Las dependencias de Spring en `commons/pom.xml` son `provided`: commons compila contra ellas, pero no las lleva en su JAR. Cada microservicio tiene que declarar:

- `spring-boot-starter-webmvc`
- `spring-boot-starter-validation`
- `spring-boot-starter-security-oauth2-resource-server`

## Tests

| Test | Qué comprueba |
|---|---|
| `GlobalExceptionHandlerTest` | Cada excepción devuelve el status y el formato correctos, las de dominio se traducen como su clase base, sin token no responde el handler, un 500 no expone detalles y los errores de Spring conservan su status. |
| `SeguridadErrorHandlerTest` | El 401 y el 403 se escriben en JSON con el formato estándar, y el 401 lleva `WWW-Authenticate: Bearer`. |
| `KeycloakRolesConverterTest` | Los roles pasan a `ROLE_*`, y un token sin roles no da autoridades. |
| `CommonsAutoConfigurationTest` | La clase está declarada en el archivo `.imports` y registra los tres beans. |

## Cómo verificarlo

Desde la raíz del repositorio, en Git Bash:

```bash
./build.sh
```

Tiene que mostrar `Tests run: 21, Failures: 0` y `BUILD SUCCESS`. El JAR queda instalado en `~/.m2/repository/ar/edu/utnfc/backend/commons/1.0.0/`.

También se probó el JAR instalado en una aplicación Boot descartable, con seguridad activa y tokens simulados, sin Keycloak real:

| Caso | Resultado |
|---|---|
| Sin token, endpoint protegido | 401 en formato estándar, con `WWW-Authenticate: Bearer` |
| Sin token, endpoint público con `@PreAuthorize` | 401 en formato estándar |
| Token vencido | 401 en formato estándar |
| Token ADMIN | 200: el convertidor de roles se registró solo |
| Token CICLISTA en regla de URL (`requestMatchers`) | 403 en formato estándar |
| Token CICLISTA en `@PreAuthorize("hasRole('ADMIN')")` | 403 en formato estándar |
| Lanza `ConflictoException` | 409 en formato estándar |
| Lanza `ServicioExternoException` | 502 en formato estándar |
| Lanza `IllegalStateException` | 500 con mensaje genérico; el detalle solo en el log |
| Ruta inexistente | 404 en formato estándar |
| Método no permitido | 405 en formato estándar |

## Pendiente

1. **Keycloak real:** falta probar con un token real, que recién existe a partir de la etapa 2.
2. **Gateway:** sus 401 y 403 no pasan por commons y se configuran en la etapa 7.
