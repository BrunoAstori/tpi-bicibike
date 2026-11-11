package ar.edu.utnfc.backend.carreras.dto;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.LocalDate;

public record CarreraRequest(
        @NotNull Long circuitoId,
        @NotBlank String nombre,
        @NotNull @FutureOrPresent LocalDate fecha,
        @NotNull @Positive BigDecimal precio,
        @NotNull @Positive Integer tiempoLimiteMin) {
}
