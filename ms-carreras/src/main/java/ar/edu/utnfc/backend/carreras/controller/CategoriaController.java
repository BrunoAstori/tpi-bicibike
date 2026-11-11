package ar.edu.utnfc.backend.carreras.controller;

import ar.edu.utnfc.backend.carreras.dto.CategoriaRequest;
import ar.edu.utnfc.backend.carreras.dto.CategoriaResponse;
import ar.edu.utnfc.backend.carreras.service.CategoriaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/carreras/{carreraId}/categorias")
@Tag(name = "Categorías")
public class CategoriaController {

    private final CategoriaService categoriaService;

    public CategoriaController(CategoriaService categoriaService) {
        this.categoriaService = categoriaService;
    }

    @PostMapping
    @Operation(summary = "Agregar una categoría con rango de edad, género y rango de dorsales (Organizador)",
            description = "422 si el rango de edad se superpone con otra categoría del mismo género en la carrera (D22).")
    public ResponseEntity<CategoriaResponse> crear(@PathVariable Long carreraId,
            @Valid @RequestBody CategoriaRequest request) {
        CategoriaResponse creada = categoriaService.crear(carreraId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @GetMapping
    @Operation(summary = "Consultar las categorías de una carrera (Público)")
    public List<CategoriaResponse> listar(@PathVariable Long carreraId) {
        return categoriaService.listar(carreraId);
    }

    @PutMapping("/{categoriaId}")
    @Operation(summary = "Modificar una categoría de una carrera en borrador (Organizador)",
            description = "409 si la carrera está publicada; 422 si se superpone con otra categoría (D22).")
    public CategoriaResponse modificar(@PathVariable Long carreraId, @PathVariable Long categoriaId,
            @Valid @RequestBody CategoriaRequest request) {
        return categoriaService.modificar(carreraId, categoriaId, request);
    }

    @DeleteMapping("/{categoriaId}")
    @Operation(summary = "Quitar una categoría de una carrera en borrador (Organizador)",
            description = "409 si la carrera está publicada.")
    public ResponseEntity<Void> eliminar(@PathVariable Long carreraId, @PathVariable Long categoriaId) {
        categoriaService.eliminar(carreraId, categoriaId);
        return ResponseEntity.noContent().build();
    }
}
