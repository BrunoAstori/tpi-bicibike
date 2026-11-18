package ar.edu.utnfc.backend.resultados.controller;

import ar.edu.utnfc.backend.resultados.dto.ClasificacionCategoria;
import ar.edu.utnfc.backend.resultados.service.ClasificacionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/resultados/carreras/{carreraId}")
@Tag(name = "Clasificación")
public class ClasificacionController {

    private final ClasificacionService clasificacionService;

    public ClasificacionController(ClasificacionService clasificacionService) {
        this.clasificacionService = clasificacionService;
    }

    @GetMapping("/preliminar")
    @Operation(summary = "Clasificación preliminar por categoría, antes de publicar (Organizador, Administrador)",
            description = "RN18: por tiempo ascendente, empate = misma posición, diferencias con el anterior y con el"
                    + " primero; DNF al final; DNS no figura.")
    public List<ClasificacionCategoria> preliminar(@PathVariable Long carreraId) {
        return clasificacionService.preliminar(carreraId);
    }

    @PatchMapping("/publicacion")
    @Operation(summary = "Publicar la clasificación oficial (Administrador)",
            description = "RN19: 409 si el cronometraje no está cerrado, si ya se publicó o si quedan tiempos"
                    + " EN_REVISION.")
    public List<ClasificacionCategoria> publicar(@PathVariable Long carreraId) {
        return clasificacionService.publicar(carreraId);
    }

    @GetMapping
    @SecurityRequirements   // público: sin token
    @Operation(summary = "Resultados publicados de una carrera (Público)", description = "404 si no se publicaron.")
    public List<ClasificacionCategoria> publicados(@PathVariable Long carreraId) {
        return clasificacionService.publicados(carreraId);
    }

    @GetMapping("/categorias/{categoriaId}")
    @SecurityRequirements   // público: sin token
    @Operation(summary = "Clasificación publicada de una categoría (Público)")
    public ClasificacionCategoria publicadosDeCategoria(@PathVariable Long carreraId, @PathVariable Long categoriaId) {
        return clasificacionService.publicadosDeCategoria(carreraId, categoriaId);
    }
}
