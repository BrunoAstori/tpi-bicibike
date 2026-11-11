package ar.edu.utnfc.backend.carreras.dto;

import ar.edu.utnfc.backend.carreras.entity.Circuito;
import java.time.OffsetDateTime;
import java.util.List;

public record CircuitoResponse(
        Long id,
        String nombre,
        double distanciaKm,
        String trazado,
        OffsetDateTime fechaTrazado,
        List<PuntoControlResponse> puntos) {

    public static CircuitoResponse desde(Circuito circuito) {
        return new CircuitoResponse(circuito.getId(), circuito.getNombre(), circuito.getDistanciaKm(),
                circuito.getTrazado(), circuito.getFechaTrazado(),
                circuito.getPuntos().stream().map(PuntoControlResponse::desde).toList());
    }
}
