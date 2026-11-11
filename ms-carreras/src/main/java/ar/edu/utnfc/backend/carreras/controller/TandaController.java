package ar.edu.utnfc.backend.carreras.controller;

import ar.edu.utnfc.backend.carreras.dto.TandaRequest;
import ar.edu.utnfc.backend.carreras.dto.TandaResponse;
import ar.edu.utnfc.backend.carreras.service.TandaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/carreras/{carreraId}/tandas")
@Tag(name = "Tandas")
public class TandaController {

    private final TandaService tandaService;

    public TandaController(TandaService tandaService) {
        this.tandaService = tandaService;
    }

    @PostMapping
    @Operation(summary = "Agregar una tanda de largada con su hora y categorías (Organizador)",
            description = "El número de tanda se asigna solo. 422 si alguna categoría no es de la carrera.")
    public ResponseEntity<TandaResponse> crear(@PathVariable Long carreraId, @Valid @RequestBody TandaRequest request) {
        TandaResponse creada = tandaService.crear(carreraId, request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @GetMapping
    @Operation(summary = "Consultar las tandas y horarios de largada (Público)")
    public List<TandaResponse> listar(@PathVariable Long carreraId) {
        return tandaService.listar(carreraId);
    }

    @PutMapping("/{tandaId}")
    @Operation(summary = "Modificar el horario o las categorías de una tanda (Organizador)",
            description = "Las categorías que no vienen en la lista quedan sin tanda.")
    public TandaResponse modificar(@PathVariable Long carreraId, @PathVariable Long tandaId,
            @Valid @RequestBody TandaRequest request) {
        return tandaService.modificar(carreraId, tandaId, request);
    }
}
