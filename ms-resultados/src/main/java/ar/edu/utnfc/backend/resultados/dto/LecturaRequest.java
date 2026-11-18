package ar.edu.utnfc.backend.resultados.dto;

import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;

/** D03: lo único que manda el chip. La carrera y el punto de control los deduce el sistema. */
public record LecturaRequest(
        @NotNull Long idCiclista,
        @NotNull Double latitud,
        @NotNull Double longitud,
        @NotNull OffsetDateTime hora) {
}
