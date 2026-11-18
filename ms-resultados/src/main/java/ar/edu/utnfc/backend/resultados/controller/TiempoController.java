package ar.edu.utnfc.backend.resultados.controller;

import ar.edu.utnfc.backend.resultados.dto.CorreccionRequest;
import ar.edu.utnfc.backend.resultados.dto.MotivoRequest;
import ar.edu.utnfc.backend.resultados.dto.TiempoResponse;
import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.service.TiempoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/resultados")
@Tag(name = "Tiempos y cronometraje")
public class TiempoController {

    private final TiempoService tiempoService;

    public TiempoController(TiempoService tiempoService) {
        this.tiempoService = tiempoService;
    }

    @GetMapping("/carreras/{carreraId}/tiempos")
    @Operation(summary = "Listar los tiempos de una carrera, opcionalmente por estado (Organizador, Administrador)")
    public List<TiempoResponse> listar(@PathVariable Long carreraId,
            @RequestParam(required = false) EstadoTiempo estado) {
        return tiempoService.listar(carreraId, estado);
    }

    @GetMapping("/tiempos/{id}")
    @Operation(summary = "Detalle de un tiempo con sus lecturas e inconsistencias (Organizador, Administrador)")
    public TiempoResponse obtener(@PathVariable Long id) {
        return tiempoService.obtener(id);
    }

    @PatchMapping("/carreras/{carreraId}/cierre")
    @Operation(summary = "Cerrar el cronometraje y marcar DNF y DNS (Organizador)",
            description = "RN17: con lecturas y sin llegada → DNF; sin lecturas → DNS. 409 antes de la largada o si"
                    + " ya estaba cerrado. También se cierra solo al vencer el tiempo límite.")
    public List<TiempoResponse> cerrar(@PathVariable Long carreraId) {
        return tiempoService.cerrar(carreraId);
    }

    @PatchMapping("/tiempos/{id}/validacion")
    @Operation(summary = "Validar un tiempo EN_REVISION (Administrador)",
            description = "F15. 409 si no está EN_REVISION o si el cronometraje sigue abierto.")
    public TiempoResponse validar(@PathVariable Long id, @Valid @RequestBody MotivoRequest request) {
        return tiempoService.validar(id, request.motivo());
    }

    @PatchMapping("/tiempos/{id}/correccion")
    @Operation(summary = "Corregir la salida y/o la llegada de un tiempo EN_REVISION, con motivo (Administrador)",
            description = "F15. Recalcula el tiempo y queda VALIDADO.")
    public TiempoResponse corregir(@PathVariable Long id, @Valid @RequestBody CorreccionRequest request) {
        return tiempoService.corregir(id, request);
    }

    @PatchMapping("/tiempos/{id}/descarte")
    @Operation(summary = "Descartar un tiempo EN_REVISION: el ciclista figura como DNF (Administrador)")
    public TiempoResponse descartar(@PathVariable Long id, @Valid @RequestBody MotivoRequest request) {
        return tiempoService.descartar(id, request.motivo());
    }
}
