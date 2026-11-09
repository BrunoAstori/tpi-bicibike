package ar.edu.utnfc.backend.commons;

import ar.edu.utnfc.backend.commons.error.GlobalExceptionHandler;
import ar.edu.utnfc.backend.commons.seguridad.KeycloakRolesConverter;
import ar.edu.utnfc.backend.commons.seguridad.SeguridadErrorHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import tools.jackson.databind.json.JsonMapper;

/**
 * Se activa sola al agregar commons como dependencia, porque está listada en
 * META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports.
 */
@AutoConfiguration
public class CommonsAutoConfiguration {

    @Bean
    public GlobalExceptionHandler globalExceptionHandler() {
        return new GlobalExceptionHandler();
    }

    // Spring Security no lo toma solo: cada servicio lo engancha en su SecurityFilterChain (ver la clase).
    @Bean
    public SeguridadErrorHandler seguridadErrorHandler(JsonMapper jsonMapper) {
        return new SeguridadErrorHandler(jsonMapper);
    }

    // Spring Security usa este bean automáticamente al validar el JWT del resource server.
    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRolesConverter());
        return converter;
    }
}