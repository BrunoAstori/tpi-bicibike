package ar.edu.utnfc.backend.resultados.dto;

import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import java.time.OffsetDateTime;
import java.util.List;

public record TiempoResponse(
        Long id,
        Long carreraId,
        Long ciclistaId,
        int dorsal,
        String nombre,
        String categoriaNombre,
        EstadoTiempo estado,
        OffsetDateTime salida,
        OffsetDateTime llegada,
        Long tiempoTotalSeg,
        String tiempoTotal,
        Double velocidadKmh,
        String observaciones,
        String revision,
        List<LecturaResponse> lecturas) {

    public static TiempoResponse desde(Tiempo t, List<LecturaResponse> lecturas) {
        Participante p = t.getParticipante();
        return new TiempoResponse(t.getId(), p.getCarreraId(), p.getCiclistaId(), p.getDorsal(), p.getNombre(),
                p.getCategoriaNombre(), t.getEstado(), t.getSalida(), t.getLlegada(), t.getTiempoTotalSeg(),
                FilaClasificacion.formato(t.getTiempoTotalSeg()), t.getVelocidadKmh(), t.getObservaciones(),
                t.getRevision(), lecturas);
    }
}
