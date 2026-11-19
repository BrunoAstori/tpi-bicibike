package ar.edu.utnfc.backend.inscripciones.dto;

import ar.edu.utnfc.backend.inscripciones.entity.Inscripcion;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/** Inscripto confirmado, con lo que ms-resultados copia para cronometrar (padrón). */
public record ParticipanteResponse(
        Long inscripcionId,
        Long ciclistaId,
        String keycloakId,
        String nombre,
        Long carreraId,
        LocalDate fechaCarrera,
        int dorsal,
        Long categoriaId,
        String categoriaNombre,
        OffsetDateTime largada) {

    public static ParticipanteResponse desde(Inscripcion i) {
        return new ParticipanteResponse(i.getId(), i.getCiclista().getId(), i.getCiclista().getKeycloakId(),
                i.getCiclista().getNombre() + " " + i.getCiclista().getApellido(), i.getCarreraId(),
                i.getFechaCarrera(), i.getDorsal(), i.getCategoriaId(), i.getCategoriaNombre(), i.getLargada());
    }
}
