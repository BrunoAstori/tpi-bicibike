package ar.edu.utnfc.backend.carreras.controller;

import ar.edu.utnfc.backend.carreras.dto.CarreraRequest;
import ar.edu.utnfc.backend.carreras.dto.CarreraResponse;
import ar.edu.utnfc.backend.carreras.service.CarreraService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/carreras")
@Tag(name = "Carreras")
public class CarreraController {

    private final CarreraService carreraService;

    public CarreraController(CarreraService carreraService) {
        this.carreraService = carreraService;
    }

    @PostMapping
    @Operation(summary = "Registrar una carrera en borrador (Organizador)")
    public ResponseEntity<CarreraResponse> crear(@Valid @RequestBody CarreraRequest request) {
        CarreraResponse creada = carreraService.crear(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @GetMapping
    @Operation(summary = "Listar las carreras publicadas, con filtro opcional por fecha (Público)")
    public List<CarreraResponse> listar(@RequestParam(required = false) LocalDate fecha) {
        return carreraService.listarPublicadas(fecha);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar el detalle de una carrera, en cualquier estado (Público)")
    public CarreraResponse obtener(@PathVariable Long id) {
        return carreraService.obtener(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar los datos de una carrera en borrador (Organizador)",
            description = "409 si ya está publicada (la aprobación de cambios, F20, no está implementada).")
    public CarreraResponse modificar(@PathVariable Long id, @Valid @RequestBody CarreraRequest request) {
        return carreraService.modificar(id, request);
    }

    @PatchMapping("/{id}/publicacion")
    @Operation(summary = "Publicar una carrera y abrir las inscripciones (Organizador)",
            description = "409 si ya está publicada; 422 si no tiene categorías o tandas, o hay categorías sin tanda.")
    public CarreraResponse publicar(@PathVariable Long id) {
        return carreraService.publicar(id);
    }
}
