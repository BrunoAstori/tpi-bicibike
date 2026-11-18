package ar.edu.utnfc.backend.pagos.config;

import static ar.edu.utnfc.backend.commons.seguridad.Roles.ADMIN;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.CICLISTA;

import ar.edu.utnfc.backend.commons.seguridad.SeguridadErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/** RN20: acceso por rol de Keycloak (docs/04 y docs/06). La propiedad del pago se controla en el service. */
@Configuration
public class SeguridadConfig {

    @Bean
    public SecurityFilterChain seguridad(HttpSecurity http, SeguridadErrorHandler errores) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/actuator/health")
                        .permitAll()
                        // F07: Mercado Pago no manda token. RN07: el aviso se verifica consultando a Mercado Pago.
                        .requestMatchers(HttpMethod.POST, "/api/pagos/webhook").permitAll()
                        // F06: el ciclista pide el cobro de su inscripción
                        .requestMatchers(HttpMethod.POST, "/api/pagos").hasRole(CICLISTA)
                        .requestMatchers(HttpMethod.GET, "/api/pagos/*").hasAnyRole(CICLISTA, ADMIN)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(errores))     // token vencido o inválido → 401
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(errores)      // sin token → 401
                        .accessDeniedHandler(errores));         // rol insuficiente → 403
        return http.build();
    }
}
