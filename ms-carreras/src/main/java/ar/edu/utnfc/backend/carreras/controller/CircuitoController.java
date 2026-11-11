package ar.edu.utnfc.backend.carreras.controller;

import ar.edu.utnfc.backend.carreras.dto.CircuitoRequest;
import ar.edu.utnfc.backend.carreras.dto.CircuitoResponse;
import ar.edu.utnfc.backend.carreras.service.CircuitoService;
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
@RequestMapping("/api/circuitos")
@Tag(name = "Circuitos")
public class CircuitoController {

    private final CircuitoService circuitoService;

    public CircuitoController(CircuitoService circuitoService) {
        this.circuitoService = circuitoService;
    }

    @PostMapping
    @Operation(summary = "Crear un circuito trazándolo con OSRM (Organizador)",
            description = "422 si faltan salida o llegada; 502 si OSRM no responde o no encuentra ruta (RN10).")
    public ResponseEntity<CircuitoResponse> crear(@Valid @RequestBody CircuitoRequest request) {
        CircuitoResponse creado = circuitoService.crear(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @GetMapping
    @Operation(summary = "Listar los circuitos (Organizador, Administrador)")
    public List<CircuitoResponse> listar() {
        return circuitoService.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar trazado, distancia y puntos de control (Organizador, Administrador, Servicio)")
    public CircuitoResponse obtener(@PathVariable Long id) {
        return circuitoService.obtener(id);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modificar los puntos y volver a trazar con OSRM (Organizador)",
            description = "409 si el circuito tiene carreras publicadas.")
    public CircuitoResponse modificar(@PathVariable Long id, @Valid @RequestBody CircuitoRequest request) {
        return circuitoService.modificar(id, request);
    }
}
