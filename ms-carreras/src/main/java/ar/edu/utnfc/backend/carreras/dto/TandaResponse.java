package ar.edu.utnfc.backend.carreras.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalTime;
import java.util.List;

public record TandaResponse(
        Long id,
        Long carreraId,
        int numero,
        @Schema(type = "string", example = "08:00:00") LocalTime horaLargada,
        List<Long> categoriaIds) {
}
