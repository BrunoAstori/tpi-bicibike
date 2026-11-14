package ar.edu.utnfc.backend.inscripciones.controller;

import ar.edu.utnfc.backend.inscripciones.dto.CiclistaRequest;
import ar.edu.utnfc.backend.inscripciones.dto.CiclistaResponse;
import ar.edu.utnfc.backend.inscripciones.service.CiclistaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/ciclistas")
@Tag(name = "Ciclistas")
public class CiclistaController {

    private final CiclistaService ciclistaService;

    public CiclistaController(CiclistaService ciclistaService) {
        this.ciclistaService = ciclistaService;
    }

    @PostMapping
    @Operation(summary = "Completar el perfil del ciclista autenticado (Ciclista)",
            description = "409 si ya tiene perfil o el documento es de otro ciclista. El email se toma del token.")
    public ResponseEntity<CiclistaResponse> crear(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CiclistaRequest request) {
        CiclistaResponse creado = ciclistaService.crear(jwt.getSubject(), jwt.getClaimAsString("email"), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @GetMapping("/me")
    @Operation(summary = "Consultar el perfil propio (Ciclista)")
    public CiclistaResponse obtenerPropio(@AuthenticationPrincipal Jwt jwt) {
        return ciclistaService.obtenerPropio(jwt.getSubject());
    }

    @PutMapping("/me")
    @Operation(summary = "Actualizar los datos del perfil propio (Ciclista)")
    public CiclistaResponse modificarPropio(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CiclistaRequest request) {
        return ciclistaService.modificarPropio(jwt.getSubject(), request);
    }

    @GetMapping
    @Operation(summary = "Listar los ciclistas registrados (Organizador, Administrador)")
    public List<CiclistaResponse> listar() {
        return ciclistaService.listar();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar los datos de un ciclista (Organizador, Administrador)")
    public CiclistaResponse obtener(@PathVariable Long id) {
        return ciclistaService.obtener(id);
    }
}
