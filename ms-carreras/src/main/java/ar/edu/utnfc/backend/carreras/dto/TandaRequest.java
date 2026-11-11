package ar.edu.utnfc.backend.carreras.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.LocalTime;
import java.util.List;

public record TandaRequest(
        @Schema(type = "string", example = "08:00")
        @NotNull LocalTime horaLargada,
        @Schema(description = "Categorías de la carrera que largan en esta tanda")
        @NotNull List<@NotNull Long> categoriaIds) {
}
