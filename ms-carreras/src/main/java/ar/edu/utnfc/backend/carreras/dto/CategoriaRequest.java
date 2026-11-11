package ar.edu.utnfc.backend.carreras.dto;

import ar.edu.utnfc.backend.carreras.entity.Genero;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CategoriaRequest(
        @NotBlank String nombre,
        @NotNull Genero genero,
        @Schema(description = "Edad cumplida al 31/12 del año de la carrera")
        @NotNull @Min(0) @Max(99) Integer edadMin,
        @Schema(description = "99 = sin tope (60+, 45+)")
        @NotNull @Min(0) @Max(99) Integer edadMax,
        @NotNull @Positive Integer dorsalDesde,
        @NotNull @Positive Integer dorsalHasta) {

    @JsonIgnore
    @AssertTrue(message = "edadMin no puede ser mayor que edadMax")
    public boolean isRangoDeEdadValido() {
        return edadMin == null || edadMax == null || edadMin <= edadMax;
    }

    @JsonIgnore
    @AssertTrue(message = "dorsalDesde no puede ser mayor que dorsalHasta")
    public boolean isRangoDeDorsalesValido() {
        return dorsalDesde == null || dorsalHasta == null || dorsalDesde <= dorsalHasta;
    }
}
