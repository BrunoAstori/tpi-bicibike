package ar.edu.utnfc.backend.pagos.controller;

import static ar.edu.utnfc.backend.commons.seguridad.Roles.ADMIN;

import ar.edu.utnfc.backend.pagos.dto.PagoRequest;
import ar.edu.utnfc.backend.pagos.dto.PagoResponse;
import ar.edu.utnfc.backend.pagos.service.PagoService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/pagos")
@Tag(name = "Pagos")
public class PagoController {

    private static final Logger log = LoggerFactory.getLogger(PagoController.class);

    private final PagoService pagoService;

    public PagoController(PagoService pagoService) {
        this.pagoService = pagoService;
    }

    @PostMapping
    @Operation(summary = "Generar el cobro de una inscripción propia en Mercado Pago (Ciclista propio)",
            description = "201 con el enlace de pago (linkPago = init_point) y el pago PENDIENTE. Si ya había un cobro"
                    + " pendiente devuelve el mismo. 403 inscripción ajena; 404 no existe; 409 no está PENDIENTE_PAGO;"
                    + " 502 Mercado Pago falló; 503 ms-inscripciones no responde.")
    public ResponseEntity<PagoResponse> crear(@Parameter(hidden = true) JwtAuthenticationToken auth,
            @Valid @RequestBody PagoRequest request) {
        PagoResponse pago = pagoService.crear(request.inscripcionId(), auth.getToken().getSubject(),
                auth.getToken().getTokenValue());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(pago.id()).toUri();
        return ResponseEntity.created(location).body(pago);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consultar el estado de un pago (Ciclista propio, Administrador)")
    public PagoResponse obtener(@Parameter(hidden = true) JwtAuthenticationToken auth, @PathVariable Long id) {
        boolean esAdmin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_" + ADMIN));
        return pagoService.obtener(id, auth.getToken().getSubject(), esAdmin);
    }

    /**
     * Mercado Pago avisa con ?type=payment&data.id=... (webhook) o ?topic=payment&id=... (IPN, formato viejo).
     * El cuerpo no se lee: RN07, todo se verifica consultando a Mercado Pago.
     */
    @PostMapping("/webhook")
    @SecurityRequirements   // público: sin token
    @Operation(summary = "Recibir el aviso de Mercado Pago, verificar el pago y confirmar la inscripción (Público)",
            description = "Siempre 200: Mercado Pago solo necesita saber que el aviso llegó."
                    + " Idempotente: un aviso repetido no cambia nada (RN07).")
    public ResponseEntity<Void> webhook(@RequestParam(required = false) String type,
            @RequestParam(name = "data.id", required = false) String dataId,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) String id) {
        try {
            pagoService.procesarWebhook(type != null ? type : topic, dataId != null ? dataId : id);
        } catch (RuntimeException ex) {
            // shortcut: si Mercado Pago no responde, el aviso se pierde (MP no reintenta tras un 200); se ve en el log.
            log.error("No se pudo procesar el webhook (type {}, id {})", type != null ? type : topic,
                    dataId != null ? dataId : id, ex);
        }
        return ResponseEntity.ok().build();
    }
}
