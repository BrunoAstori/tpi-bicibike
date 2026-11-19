package ar.edu.utnfc.backend.resultados.controller;

import ar.edu.utnfc.backend.resultados.dto.LecturaRequest;
import ar.edu.utnfc.backend.resultados.dto.LecturaResponse;
import ar.edu.utnfc.backend.resultados.service.LecturaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/lecturas")
@Tag(name = "Lecturas del chip")
public class LecturaController {

    private final LecturaService lecturaService;

    public LecturaController(LecturaService lecturaService) {
        this.lecturaService = lecturaService;
    }

    @PostMapping
    @Operation(summary = "Registrar una lectura del chip: { idCiclista, latitud, longitud, hora } (Chip)",
            description = "201 con el punto asignado (SALIDA, CHECKPOINT o LLEGADA). 200 si es repetida y se ignora"
                    + " (RN14). 422 sin inscripción confirmada ese día o fuera del circuito (RN11, RN12);"
                    + " 409 en más de una carrera ese día o cronometraje cerrado; 503 si hace falta copiar el padrón"
                    + " y ms-inscripciones o ms-carreras no responden.")
    public ResponseEntity<LecturaResponse> registrar(@Valid @RequestBody LecturaRequest request) {
        LecturaResponse lectura = lecturaService.registrar(request);
        // Sin Location: no hay GET de una lectura suelta; se ven en el detalle del tiempo.
        return ResponseEntity.status(lectura.repetida() ? HttpStatus.OK : HttpStatus.CREATED).body(lectura);
    }

    @GetMapping
    @Operation(summary = "Consultar las lecturas de una carrera o, con ciclistaId, de un ciclista (Organizador,"
            + " Administrador)")
    public List<LecturaResponse> listar(@RequestParam Long carreraId, @RequestParam(required = false) Long ciclistaId) {
        return lecturaService.listar(carreraId, ciclistaId);
    }
}
