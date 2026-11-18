package ar.edu.utnfc.backend.inscripciones.controller;

import static ar.edu.utnfc.backend.commons.seguridad.Roles.ADMIN;
import static ar.edu.utnfc.backend.commons.seguridad.Roles.ORGANIZADOR;

import ar.edu.utnfc.backend.inscripciones.dto.InscripcionRequest;
import ar.edu.utnfc.backend.inscripciones.dto.InscripcionResponse;
import ar.edu.utnfc.backend.inscripciones.dto.ParticipanteResponse;
import ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion;
import ar.edu.utnfc.backend.inscripciones.service.InscripcionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** El ciclista siempre sale del token (sub), nunca del cuerpo ni de la URL. */
@RestController
@RequestMapping("/api/inscripciones")
@Tag(name = "Inscripciones")
public class InscripcionController {

    private final InscripcionService inscripcionService;

    public InscripcionController(InscripcionService inscripcionService) {
        this.inscripcionService = inscripcionService;
    }

    @PostMapping
    @Operation(summary = "Inscribirse en una carrera: valida, asigna categoría y dorsal (Ciclista)",
            description = "201 PENDIENTE_PAGO. 409 carrera no publicada, inscripción cerrada, duplicada o sin dorsales"
                    + " (RN01, RN03, RN05); 422 perfil incompleto o sin categoría (RN02, RN04);"
                    + " 503 si ms-carreras no responde.")
    public ResponseEntity<InscripcionResponse> inscribir(@Parameter(hidden = true) JwtAuthenticationToken auth,
            @Valid @RequestBody InscripcionRequest request) {
        InscripcionResponse creada = inscripcionService.inscribir(auth.getToken().getSubject(), request.carreraId());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(creada.id()).toUri();
        return ResponseEntity.created(location).body(creada);
    }

    @GetMapping("/mias")
    @Operation(summary = "Consultar las inscripciones propias con estado, dorsal y pago (Ciclista)")
    public List<InscripcionResponse> listarPropias(@Parameter(hidden = true) JwtAuthenticationToken auth) {
        return inscripcionService.listarPropias(auth.getToken().getSubject());
    }

    @GetMapping("/padron")
    @Operation(summary = "Padrón de inscriptos confirmados de una carrera, con dorsal y categoría"
            + " (Servicio interno: ms-resultados)")
    public List<ParticipanteResponse> padron(@RequestParam Long carreraId) {
        return inscripcionService.padron(carreraId);
    }

    @GetMapping("/confirmada")
    @Operation(summary = "Inscripciones confirmadas de un ciclista en carreras de una fecha (Servicio interno: ms-resultados)",
            description = "Lista vacía si no tiene ninguna; ms-resultados aplica RN11 (0 → 422, más de una → 409).")
    public List<ParticipanteResponse> confirmadas(@RequestParam Long ciclistaId, @RequestParam LocalDate fecha) {
        return inscripcionService.confirmadas(ciclistaId, fecha);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar una inscripción (Ciclista propio, Organizador, Administrador)",
            description = "403 si un ciclista consulta la inscripción de otro.")
    public InscripcionResponse obtener(@Parameter(hidden = true) JwtAuthenticationToken auth, @PathVariable Long id) {
        return inscripcionService.obtener(id, auth.getToken().getSubject(), esOrganizadorOAdmin(auth));
    }

    @GetMapping
    @Operation(summary = "Listar las inscripciones de una carrera, opcionalmente por estado (Organizador, Administrador)")
    public List<InscripcionResponse> listarPorCarrera(@RequestParam Long carreraId,
            @RequestParam(required = false) EstadoInscripcion estado) {
        return inscripcionService.listarPorCarrera(carreraId, estado);
    }

    @PatchMapping("/{id}/cancelacion")
    @Operation(summary = "Cancelar una inscripción propia (Ciclista propio)",
            description = "Indica si corresponde reembolso (RN09: estaba CONFIRMADA y faltan 72 h o más)."
                    + " 409 si la carrera ya largó o la inscripción ya estaba vencida o cancelada.")
    public InscripcionResponse cancelar(@Parameter(hidden = true) JwtAuthenticationToken auth, @PathVariable Long id) {
        return inscripcionService.cancelar(id, auth.getToken().getSubject());
    }

    @PatchMapping("/{id}/confirmacion")
    @Operation(summary = "Confirmar una inscripción por pago aprobado, idempotente (Servicio interno: ms-pagos)",
            description = "RN08: PENDIENTE_PAGO → CONFIRMADA; si ya estaba CONFIRMADA no cambia nada;"
                    + " 409 si estaba VENCIDA o CANCELADA (el pago queda para reembolso).")
    public InscripcionResponse confirmar(@PathVariable Long id) {
        return inscripcionService.confirmar(id);
    }

    private static boolean esOrganizadorOAdmin(JwtAuthenticationToken auth) {
        return auth.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                .anyMatch(rol -> rol.equals("ROLE_" + ORGANIZADOR) || rol.equals("ROLE_" + ADMIN));
    }
}
