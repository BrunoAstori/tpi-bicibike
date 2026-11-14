package ar.edu.utnfc.backend.inscripciones.dto;

import jakarta.validation.constraints.NotNull;

/** El ciclista sale del token; la categoría y el dorsal los asigna el sistema (RN04, RN05). */
public record InscripcionRequest(@NotNull Long carreraId) {
}
