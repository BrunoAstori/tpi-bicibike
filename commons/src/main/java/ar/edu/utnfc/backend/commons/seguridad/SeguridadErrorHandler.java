package ar.edu.utnfc.backend.commons.seguridad;

import ar.edu.utnfc.backend.commons.error.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escribe en formato estándar los 401 y 403 que Spring Security resuelve en sus filtros,
 * antes de llegar a los controllers y al {@code GlobalExceptionHandler}.
 *
 * <p>La autoconfiguración de commons ya lo registra como bean. Cada servicio lo engancha así:
 * <pre>{@code
 * @Bean
 * SecurityFilterChain seguridad(HttpSecurity http, SeguridadErrorHandler errores) throws Exception {
 *     http.authorizeHttpRequests(...)
 *         .oauth2ResourceServer(o -> o.jwt(Customizer.withDefaults())
 *                 .authenticationEntryPoint(errores))       // token vencido o inválido
 *         .exceptionHandling(e -> e
 *                 .authenticationEntryPoint(errores)        // sin token
 *                 .accessDeniedHandler(errores));           // rol insuficiente
 *     return http.build();
 * }
 * }</pre>
 */
public class SeguridadErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final Logger log = LoggerFactory.getLogger(SeguridadErrorHandler.class);

    private final JsonMapper jsonMapper;

    public SeguridadErrorHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException ex)
            throws IOException {
        log.warn("Autenticación rechazada en {}: {}", request.getRequestURI(), ex.getMessage());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        escribir(request, response, HttpStatus.UNAUTHORIZED, "NO_AUTENTICADO", "Se requiere un token válido");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        log.warn("Acceso denegado a {} para {}", request.getRequestURI(), request.getRemoteUser());
        escribir(request, response, HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "No tiene permiso para realizar esta operación");
    }

    private void escribir(HttpServletRequest request, HttpServletResponse response, HttpStatus status, String codigo,
            String mensaje) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), new ErrorResponse(
                Instant.now(), status.value(), codigo, mensaje, request.getRequestURI(), Map.of()));
    }
}
