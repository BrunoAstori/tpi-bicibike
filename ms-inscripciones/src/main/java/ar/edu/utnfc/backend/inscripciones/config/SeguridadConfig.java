package ar.edu.utnfc.backend.inscripciones.config;

import static ar.edu.utnfc.backend.commons.seguridad.Roles.ADMIN;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.CICLISTA;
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
 * La propiedad ("el ciclista solo ve lo suyo") se controla en el service, comparando el sub del token.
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
                        // F01: perfil propio
                        .requestMatchers("/api/ciclistas/me").hasRole(CICLISTA)
                        .requestMatchers(HttpMethod.POST, "/api/ciclistas").hasRole(CICLISTA)
                        .requestMatchers(HttpMethod.GET, "/api/ciclistas", "/api/ciclistas/*").hasAnyRole(ORGANIZADOR, ADMIN)
                        // F05, F18, F09: inscribirse, ver y cancelar las propias
                        .requestMatchers(HttpMethod.POST, "/api/inscripciones").hasRole(CICLISTA)
                        .requestMatchers(HttpMethod.GET, "/api/inscripciones/mias").hasRole(CICLISTA)
                        .requestMatchers(HttpMethod.PATCH, "/api/inscripciones/*/cancelacion").hasRole(CICLISTA)
                        // F07: solo ms-pagos, con su token de servicio; un token de usuario recibe 403
                        .requestMatchers(HttpMethod.PATCH, "/api/inscripciones/*/confirmacion").hasRole(SERVICIO)
                        // Padrón e inscripción confirmada del día: solo ms-resultados, con su token de servicio.
                        // Van antes de "/api/inscripciones/*", que también coincidiría con estas rutas.
                        .requestMatchers(HttpMethod.GET, "/api/inscripciones/padron", "/api/inscripciones/confirmada")
                        .hasRole(SERVICIO)
                        // Una inscripción: el ciclista solo la propia (se controla en el service)
                        .requestMatchers(HttpMethod.GET, "/api/inscripciones/*").hasAnyRole(CICLISTA, ORGANIZADOR, ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/inscripciones").hasAnyRole(ORGANIZADOR, ADMIN)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(errores))     // token vencido o inválido → 401
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errores)      // sin token → 401
                        .accessDeniedHandler(errores));         // rol insuficiente → 403
        return http.build();
    }
}
