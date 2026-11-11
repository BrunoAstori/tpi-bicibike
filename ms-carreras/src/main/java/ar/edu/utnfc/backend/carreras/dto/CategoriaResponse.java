package ar.edu.utnfc.backend.carreras.dto;

import ar.edu.utnfc.backend.carreras.entity.Categoria;
import ar.edu.utnfc.backend.carreras.entity.Genero;

public record CategoriaResponse(
        Long id,
        Long carreraId,
        Long tandaId,
        String nombre,
        Genero genero,
        int edadMin,
        int edadMax,
        int dorsalDesde,
        int dorsalHasta) {

    public static CategoriaResponse desde(Categoria categoria) {
        Long tandaId = categoria.getTanda() == null ? null : categoria.getTanda().getId();
        return new CategoriaResponse(categoria.getId(), categoria.getCarrera().getId(), tandaId, categoria.getNombre(),
                categoria.getGenero(), categoria.getEdadMin(), categoria.getEdadMax(), categoria.getDorsalDesde(),
                categoria.getDorsalHasta());
    }
}
