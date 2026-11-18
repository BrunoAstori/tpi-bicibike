package ar.edu.utnfc.backend.resultados.dto;

import jakarta.validation.constraints.NotBlank;

/** F15: validar o descartar un tiempo, con el motivo. */
public record MotivoRequest(@NotBlank String motivo) {
}
