package ar.edu.utnfc.backend.resultados.dto;

import ar.edu.utnfc.backend.resultados.entity.Lectura;
import ar.edu.utnfc.backend.resultados.entity.TipoPunto;
import java.time.OffsetDateTime;

/** repetida = true: RN14, ya había una lectura de ese punto y esta se ignoró (se devuelve la original). */
public record LecturaResponse(
        Long id,
        Long carreraId,
        Long ciclistaId,
        int dorsal,
        int puntoOrden,
        TipoPunto tipo,
        OffsetDateTime hora,
        boolean fueraDeOrden,
        boolean repetida) {

    public static LecturaResponse desde(Lectura l, boolean repetida) {
        return new LecturaResponse(l.getId(), l.getParticipante().getCarreraId(), l.getParticipante().getCiclistaId(),
                l.getParticipante().getDorsal(), l.getPuntoOrden(), l.getTipo(), l.getMomento(), l.isFueraDeOrden(),
                repetida);
    }
}
