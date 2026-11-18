package ar.edu.utnfc.backend.resultados.dto;

import java.util.List;

public record ClasificacionCategoria(Long categoriaId, String categoriaNombre, List<FilaClasificacion> filas) {
}
