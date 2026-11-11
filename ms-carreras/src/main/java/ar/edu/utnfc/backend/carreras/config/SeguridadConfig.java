package ar.edu.utnfc.backend.carreras.config;

import static ar.edu.utnfc.backend.commons.seguridad.Roles.ADMIN;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.ORGANIZADOR;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.SERVICIO;

import ar.edu.utnfc.backend.commons.seguridad.SeguridadErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * RN20: acceso por rol de Keycloak, según docs/04-endpoints.md y docs/06-seguridad.md.
 * Los roles del token los convierte a ROLE_* el KeycloakRolesConverter de commons.
 * Las reglas se evalúan en orden: gana la primera que coincide.
 */
@Configuration
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain seguridad(HttpSecurity http, SeguridadErrorHandler errores) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Swagger y healthcheck de Docker
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health")
                        .permitAll()
                        // F04: carreras, categorías y tandas se consultan sin token
                        .requestMatchers(HttpMethod.GET, "/api/carreras/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/circuitos").hasAnyRole(ORGANIZADOR, ADMIN)
                        // ms-resultados lo consulta con token de servicio para copiar los puntos de control
                        .requestMatchers(HttpMethod.GET, "/api/circuitos/*").hasAnyRole(ORGANIZADOR, ADMIN, SERVICIO)
                        // Todo lo que modifica circuitos, carreras, categorías y tandas
                        .requestMatchers("/api/circuitos/**", "/api/carreras/**").hasRole(ORGANIZADOR)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(errores))     // token vencido o inválido → 401
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errores)      // sin token → 401
                        .accessDeniedHandler(errores));         // rol insuficiente → 403
        return http.build();
    }
}
