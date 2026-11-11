package ar.edu.utnfc.backend.carreras.dto;

import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record CarreraResponse(
        Long id,
        String nombre,
        LocalDate fecha,
        BigDecimal precio,
        int tiempoLimiteMin,
        EstadoCarrera estado,
        Long circuitoId,
        String circuitoNombre,
        double distanciaKm,
        List<String> categorias) {

    public static CarreraResponse desde(Carrera carrera, List<String> categorias) {
        return new CarreraResponse(carrera.getId(), carrera.getNombre(), carrera.getFecha(), carrera.getPrecio(),
                carrera.getTiempoLimiteMin(), carrera.getEstado(), carrera.getCircuito().getId(),
                carrera.getCircuito().getNombre(), carrera.getCircuito().getDistanciaKm(), categorias);
    }
}
