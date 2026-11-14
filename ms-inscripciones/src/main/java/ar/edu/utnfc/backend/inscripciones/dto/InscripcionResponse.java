package ar.edu.utnfc.backend.inscripciones.dto;

import ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion;
import ar.edu.utnfc.backend.inscripciones.entity.Inscripcion;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record InscripcionResponse(
        Long id,
        Long ciclistaId,
        Long carreraId,
        Long categoriaId,
        String categoriaNombre,
        LocalDate fechaCarrera,
        OffsetDateTime largada,
        BigDecimal precio,
        int dorsal,
        EstadoInscripcion estado,
        OffsetDateTime fechaInscripcion,
        OffsetDateTime venceEn,
        Long pagoId,
        OffsetDateTime fechaCancelacion,
        Boolean conReembolso) {

    public static InscripcionResponse desde(Inscripcion i) {
        return new InscripcionResponse(i.getId(), i.getCiclista().getId(), i.getCarreraId(), i.getCategoriaId(),
                i.getCategoriaNombre(), i.getFechaCarrera(), i.getLargada(), i.getPrecio(), i.getDorsal(),
                i.getEstado(), i.getFechaInscripcion(), i.getVenceEn(), i.getPagoId(), i.getFechaCancelacion(),
                i.getConReembolso());
    }
}
