package ar.edu.utnfc.backend.gateway;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Primer nivel de seguridad (D08): valida el JWT (firma con las claves de Keycloak, vigencia e issuer) y el rol por
 * ruta. Cada microservicio lo vuelve a validar y controla la propiedad ("el ciclista solo ve lo suyo").
 * Las reglas se evalúan en orden: gana la primera que coincide. Roles y endpoints: docs/04 y docs/06.
 */
@Configuration
public class SeguridadConfig {

    private static final Logger log = LoggerFactory.getLogger(SeguridadConfig.class);

    private static final String CICLISTA = "CICLISTA";
    private static final String ORGANIZADOR = "ORGANIZADOR";
    private static final String ADMIN = "ADMIN";
    private static final String CHIP = "CHIP";
    private static final String SERVICIO = "SERVICIO";

    @Bean
    public SecurityWebFilterChain seguridad(ServerHttpSecurity http) {
        http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(ex -> ex
                        // Healthcheck de Docker y Swagger de los servicios
                        .pathMatchers("/actuator/health", "/docs/**").permitAll()
                        // Públicos: Mercado Pago no manda token (el aviso se verifica consultando a Mercado Pago, RN07)
                        .pathMatchers(HttpMethod.POST, "/api/pagos/webhook").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/carreras/**").permitAll()
                        // Tiempos y preliminar están bajo /api/resultados/carreras/**: van antes de la regla pública
                        .pathMatchers(HttpMethod.GET, "/api/resultados/carreras/*/tiempos",
                                "/api/resultados/carreras/*/preliminar").hasAnyRole(ORGANIZADOR, ADMIN)
                        .pathMatchers(HttpMethod.GET, "/api/resultados/carreras/**").permitAll()
                        // Internos: solo con token de servicio; un token de usuario recibe 403
                        .pathMatchers(HttpMethod.PATCH, "/api/inscripciones/*/confirmacion").hasRole(SERVICIO)
                        .pathMatchers(HttpMethod.GET, "/api/inscripciones/padron", "/api/inscripciones/confirmada")
                        .hasRole(SERVICIO)
                        // Por rol
                        .pathMatchers(HttpMethod.POST, "/api/lecturas").hasRole(CHIP)
                        .pathMatchers(HttpMethod.GET, "/api/lecturas").hasAnyRole(ORGANIZADOR, ADMIN)
                        .pathMatchers(HttpMethod.GET, "/api/resultados/mios").hasRole(CICLISTA)
                        .pathMatchers("/api/carreras/**", "/api/circuitos/**").hasAnyRole(ORGANIZADOR, ADMIN)
                        .pathMatchers("/api/ciclistas/**", "/api/inscripciones/**")
                        .hasAnyRole(CICLISTA, ORGANIZADOR, ADMIN)
                        .pathMatchers("/api/pagos/**").hasAnyRole(CICLISTA, ADMIN)
                        .pathMatchers(HttpMethod.PATCH, "/api/resultados/carreras/*/cierre").hasRole(ORGANIZADOR)
                        .pathMatchers(HttpMethod.PATCH, "/api/resultados/**").hasRole(ADMIN)
                        .pathMatchers("/api/resultados/**").hasAnyRole(ORGANIZADOR, ADMIN)
                        .anyExchange().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(rolesDeKeycloak()))
                        .authenticationEntryPoint((exchange, e) -> error(exchange, HttpStatus.UNAUTHORIZED)))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((exchange, ex) -> error(exchange, HttpStatus.UNAUTHORIZED))
                        .accessDeniedHandler((exchange, ex) -> error(exchange, HttpStatus.FORBIDDEN)));
        return http.build();
    }

    /** realm_access.roles del token → ROLE_*. Igual que KeycloakRolesConverter de commons, que el gateway no usa (D11). */
    private static ReactiveJwtAuthenticationConverterAdapter rolesDeKeycloak() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter((Jwt jwt) -> {
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
                return List.<GrantedAuthority>of();
            }
            return roles.stream().<GrantedAuthority>map(rol -> new SimpleGrantedAuthority("ROLE_" + rol)).toList();
        });
        return new ReactiveJwtAuthenticationConverterAdapter(converter);
    }

    /** 401 y 403 con el mismo cuerpo que el formato estándar de commons (ErrorResponse). */
    private static Mono<Void> error(ServerWebExchange exchange, HttpStatus status) {
        boolean sinToken = status == HttpStatus.UNAUTHORIZED;
        String path = exchange.getRequest().getPath().value();
        log.warn("{} en {} {}", status.value(), exchange.getRequest().getMethod(), path);
        String json = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"codigo\":\"%s\",\"mensaje\":\"%s\",\"path\":\"%s\",\"errores\":{}}",
                Instant.now(), status.value(), sinToken ? "NO_AUTENTICADO" : "ACCESO_DENEGADO",
                sinToken ? "Se requiere un token válido" : "No tiene permiso para realizar esta operación", path);
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        if (sinToken) {
            response.getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return response.writeWith(Mono.just(response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8))));
    }
}
