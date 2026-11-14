package ar.edu.utnfc.backend.inscripciones.dto;

import ar.edu.utnfc.backend.inscripciones.entity.Genero;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import java.time.LocalDate;

/** Fecha de nacimiento y género se pueden completar después, pero sin ellos no se puede inscribir (RN02). */
public record CiclistaRequest(
        @NotBlank String documento,
        @NotBlank String nombre,
        @NotBlank String apellido,
        @Schema(example = "2000-05-20") @Past LocalDate fechaNacimiento,
        Genero genero) {
}
