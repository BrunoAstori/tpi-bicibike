package ar.edu.utnfc.backend.inscripciones.dto;

import ar.edu.utnfc.backend.inscripciones.entity.Ciclista;
import ar.edu.utnfc.backend.inscripciones.entity.Genero;
import java.time.LocalDate;

public record CiclistaResponse(
        Long id,
        String documento,
        String nombre,
        String apellido,
        LocalDate fechaNacimiento,
        Genero genero,
        String email,
        boolean perfilCompleto) {

    public static CiclistaResponse desde(Ciclista c) {
        return new CiclistaResponse(c.getId(), c.getDocumento(), c.getNombre(), c.getApellido(),
                c.getFechaNacimiento(), c.getGenero(), c.getEmail(), c.perfilCompleto());
    }
}
