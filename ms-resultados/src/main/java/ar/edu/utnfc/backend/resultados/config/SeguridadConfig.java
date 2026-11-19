package ar.edu.utnfc.backend.resultados.config;

import static ar.edu.utnfc.backend.commons.seguridad.Roles.ADMIN;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.CHIP;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.CICLISTA;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.ORGANIZADOR;

import ar.edu.utnfc.backend.commons.seguridad.SeguridadErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** RN20: acceso por rol de Keycloak (docs/04 y docs/06). Gana la primera regla que coincide. */
@Configuration
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain seguridad(HttpSecurity http, SeguridadErrorHandler errores) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health")
                        .permitAll()
                        // F11: las lecturas solo las manda el chip
                        .requestMatchers(HttpMethod.POST, "/api/lecturas").hasRole(CHIP)
                        .requestMatchers(HttpMethod.GET, "/api/lecturas").hasAnyRole(ORGANIZADOR, ADMIN)
                        // Resultados propios: el ciclista sale del token
                        .requestMatchers(HttpMethod.GET, "/api/resultados/mios").hasRole(CICLISTA)
                        // F13: cierre del cronometraje
                        .requestMatchers(HttpMethod.PATCH, "/api/resultados/carreras/*/cierre").hasRole(ORGANIZADOR)
                        // F15 y F16: revisión de tiempos y publicación, solo el administrador
                        .requestMatchers(HttpMethod.PATCH, "/api/resultados/tiempos/**",
                                "/api/resultados/carreras/*/publicacion").hasRole(ADMIN)
                        // Consultas internas: tiempos y clasificación preliminar
                        .requestMatchers(HttpMethod.GET, "/api/resultados/tiempos/*", "/api/resultados/carreras/*/tiempos",
                                "/api/resultados/carreras/*/preliminar").hasAnyRole(ORGANIZADOR, ADMIN)
                        // F17: resultados publicados, sin token
                        .requestMatchers(HttpMethod.GET, "/api/resultados/carreras/*",
                                "/api/resultados/carreras/*/categorias/*").permitAll()
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(errores))     // token vencido o inválido → 401
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errores)      // sin token → 401
                        .accessDeniedHandler(errores));         // rol insuficiente → 403
        return http.build();
    }
}
