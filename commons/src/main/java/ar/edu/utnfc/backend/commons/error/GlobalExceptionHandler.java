package ar.edu.utnfc.backend.commons.error;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/** Traduce las excepciones que salen de los controllers al formato {@link ErrorResponse}. */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ResponseEntity<ErrorResponse> recursoNoEncontrado(RecursoNoEncontradoException ex, HttpServletRequest request) {
        return respuesta(HttpStatus.NOT_FOUND, "RECURSO_NO_ENCONTRADO", ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ConflictoException.class)
    public ResponseEntity<ErrorResponse> conflicto(ConflictoException ex, HttpServletRequest request) {
        return respuesta(HttpStatus.CONFLICT, "CONFLICTO", ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ReglaDeNegocioException.class)
    public ResponseEntity<ErrorResponse> reglaDeNegocio(ReglaDeNegocioException ex, HttpServletRequest request) {
        return respuesta(HttpStatus.UNPROCESSABLE_CONTENT, "REGLA_DE_NEGOCIO", ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ServicioNoDisponibleException.class)
    public ResponseEntity<ErrorResponse> servicioNoDisponible(ServicioNoDisponibleException ex, HttpServletRequest request) {
        log.warn("Servicio no disponible en {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return respuesta(HttpStatus.SERVICE_UNAVAILABLE, "SERVICIO_NO_DISPONIBLE", ex.getMessage(), request, Map.of());
    }

    @ExceptionHandler(ServicioExternoException.class)
    public ResponseEntity<ErrorResponse> servicioExterno(ServicioExternoException ex, HttpServletRequest request) {
        log.warn("Falló un servicio externo en {}: {}", request.getRequestURI(), ex.getMessage(), ex);
        return respuesta(HttpStatus.BAD_GATEWAY, "SERVICIO_EXTERNO", ex.getMessage(), request, Map.of());
    }

    /** Falla un {@code @Valid} sobre el cuerpo de la solicitud. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> cuerpoInvalido(MethodArgumentNotValidException ex, HttpServletRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> agregar(errores, error.getField(), error.getDefaultMessage()));
        return respuesta(HttpStatus.BAD_REQUEST, "VALIDACION", "Hay datos inválidos en la solicitud", request, errores);
    }

    /** Falla una restricción puesta directamente en un parámetro, como {@code @RequestParam @Min(1)}. */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> parametroInvalido(HandlerMethodValidationException ex, HttpServletRequest request) {
        Map<String, String> errores = new LinkedHashMap<>();
        for (ParameterValidationResult resultado : ex.getParameterValidationResults()) {
            String parametro = resultado.getMethodParameter().getParameterName();
            resultado.getResolvableErrors().forEach(error -> agregar(errores, parametro, error.getDefaultMessage()));
        }
        return respuesta(HttpStatus.BAD_REQUEST, "VALIDACION", "Hay datos inválidos en la solicitud", request, errores);
    }

    /** Un valor que no se puede convertir al tipo pedido, como {@code /carreras/abc} con un id numérico. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> tipoInvalido(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, "VALIDACION", "Hay datos inválidos en la solicitud", request,
                Map.of(ex.getName(), "Tiene un formato inválido"));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> jsonInvalido(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, "JSON_INVALIDO", "El cuerpo de la solicitud falta o no es un JSON válido",
                request, Map.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> accesoDenegado(AccessDeniedException ex, HttpServletRequest request) {
        Authentication autenticacion = SecurityContextHolder.getContext().getAuthentication();
        // Sin token corresponde 401, no 403: se relanza para que lo resuelva el filtro de Spring Security.
        if (autenticacion == null || autenticacion instanceof AnonymousAuthenticationToken) {
            throw ex;
        }
        log.warn("Acceso denegado a {} para {}", request.getRequestURI(), autenticacion.getName());
        return respuesta(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO", "No tiene permiso para realizar esta operación",
                request, Map.of());
    }

    /** Último recurso: lo que ningún otro método atrapó. Spring elige siempre el handler más específico. */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> errorInesperado(Exception ex, HttpServletRequest request) {
        // Los errores propios de Spring MVC (ruta inexistente, método no permitido...) no son 500: conservan su status.
        if (ex instanceof org.springframework.web.ErrorResponse errorDeSpring) {
            HttpStatus status = HttpStatus.valueOf(errorDeSpring.getStatusCode().value());
            return respuesta(status, status.name(), errorDeSpring.getBody().getDetail(), request, Map.of());
        }
        log.error("Error inesperado en {} {}", request.getMethod(), request.getRequestURI(), ex);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Ocurrió un error inesperado",
                request, Map.of());
    }

    private void agregar(Map<String, String> errores, String campo, String mensaje) {
        errores.merge(campo, String.valueOf(mensaje), (actual, nuevo) -> actual + "; " + nuevo);
    }

    private ResponseEntity<ErrorResponse> respuesta(HttpStatus status, String codigo, String mensaje,
            HttpServletRequest request, Map<String, String> errores) {
        ErrorResponse cuerpo = new ErrorResponse(Instant.now(), status.value(), codigo, mensaje, request.getRequestURI(), errores);
        return ResponseEntity.status(status).body(cuerpo);
    }
}
