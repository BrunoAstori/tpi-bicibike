package ar.edu.utnfc.backend.commons.error;

import java.time.Instant;
import java.util.Map;

/** Cuerpo de toda respuesta de error. {@code errores} va vacío salvo en errores de validación. */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String codigo,
        String mensaje,
        String path,
        Map<String, String> errores) {
}
