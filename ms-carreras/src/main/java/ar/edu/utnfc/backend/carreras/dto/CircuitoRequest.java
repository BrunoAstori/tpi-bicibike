package ar.edu.utnfc.backend.carreras.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record CircuitoRequest(
        @NotBlank String nombre,
        @Schema(description = "En orden: el primero es la salida, el último la llegada y los del medio checkpoints. "
                + "Salida y llegada pueden coincidir (circuito cerrado).")
        @NotNull List<@NotNull @Valid PuntoRequest> puntos) {
}
