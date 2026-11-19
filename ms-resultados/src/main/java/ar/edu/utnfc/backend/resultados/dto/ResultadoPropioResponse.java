package ar.edu.utnfc.backend.resultados.dto;

import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.ResultadoPublicado;

/** Resultado publicado de un ciclista en una carrera. Posición y tiempo vacíos si fue DNF. */
public record ResultadoPropioResponse(
        Long carreraId,
        Long categoriaId,
        String categoriaNombre,
        int dorsal,
        Integer posicion,
        Long tiempoTotalSeg,
        String tiempoTotal,
        Long difPrimeroSeg,
        String condicion) {

    public static ResultadoPropioResponse desde(ResultadoPublicado r) {
        Participante p = r.getParticipante();
        return new ResultadoPropioResponse(r.getCarreraId(), p.getCategoriaId(), p.getCategoriaNombre(), p.getDorsal(),
                r.getPosicion(), r.getTiempoTotalSeg(), FilaClasificacion.formato(r.getTiempoTotalSeg()),
                r.getDifPrimeroSeg(), r.getCondicion());
    }
}
