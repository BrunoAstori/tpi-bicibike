package ar.edu.utnfc.backend.pagos.dto;

import jakarta.validation.constraints.NotNull;

public record PagoRequest(@NotNull Long inscripcionId) {
}
