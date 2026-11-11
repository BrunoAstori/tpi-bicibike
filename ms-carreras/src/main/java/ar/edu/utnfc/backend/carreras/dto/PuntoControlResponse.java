package ar.edu.utnfc.backend.carreras.dto;

import ar.edu.utnfc.backend.carreras.entity.PuntoControl;
import ar.edu.utnfc.backend.carreras.entity.TipoPunto;

public record PuntoControlResponse(int orden, TipoPunto tipo, double latitud, double longitud) {

    public static PuntoControlResponse desde(PuntoControl punto) {
        return new PuntoControlResponse(punto.getOrden(), punto.getTipo(), punto.getLatitud(), punto.getLongitud());
    }
}
