package ar.edu.utnfc.backend.resultados.dto;

import jakarta.validation.constraints.NotBlank;
import java.time.OffsetDateTime;

/** F15: nueva salida y/o llegada (la que venga vacía no cambia), con el motivo. */
public record CorreccionRequest(OffsetDateTime salida, OffsetDateTime llegada, @NotBlank String motivo) {
}
