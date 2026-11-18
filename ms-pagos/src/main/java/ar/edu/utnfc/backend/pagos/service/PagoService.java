package ar.edu.utnfc.backend.pagos.service;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import ar.edu.utnfc.backend.pagos.cliente.InscripcionesClient;
import ar.edu.utnfc.backend.pagos.cliente.MercadoPagoClient;
import ar.edu.utnfc.backend.pagos.dto.PagoResponse;
import ar.edu.utnfc.backend.pagos.entity.EstadoPago;
import ar.edu.utnfc.backend.pagos.entity.Pago;
import ar.edu.utnfc.backend.pagos.repository.PagoRepository;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PagoService {

    private static final Logger log = LoggerFactory.getLogger(PagoService.class);

    private final PagoRepository pagoRepository;
    private final InscripcionesClient inscripcionesClient;
    private final MercadoPagoClient mercadoPagoClient;

    public PagoService(PagoRepository pagoRepository, InscripcionesClient inscripcionesClient,
            MercadoPagoClient mercadoPagoClient) {
        this.pagoRepository = pagoRepository;
        this.inscripcionesClient = inscripcionesClient;
        this.mercadoPagoClient = mercadoPagoClient;
    }

    /** F06: el ciclista pide el cobro de su inscripción; se crea la preferencia en Mercado Pago. */
    public PagoResponse crear(Long inscripcionId, String keycloakId, String tokenCiclista) {
        // RN20: ms-inscripciones responde con el token del ciclista; si la inscripción es de otro, 403.
        InscripcionesClient.Inscripcion inscripcion = inscripcionesClient.inscripcion(inscripcionId, tokenCiclista);
        if (!inscripcion.pendienteDePago()) {
            throw new ConflictoException("La inscripción " + inscripcionId + " está " + inscripcion.estado()
                    + ": solo se paga una inscripción PENDIENTE_PAGO");
        }
        // Si ya hay un cobro pendiente se devuelve el mismo enlace: no se crean preferencias de más.
        Optional<Pago> pendiente = pagoRepository.findFirstByInscripcionIdAndEstadoOrderByIdDesc(
                inscripcionId, EstadoPago.PENDIENTE);
        if (pendiente.isPresent()) {
            return PagoResponse.desde(pendiente.get());
        }
        String titulo = "Inscripción carrera " + inscripcion.carreraId() + " - " + inscripcion.categoriaNombre()
                + " - dorsal " + inscripcion.dorsal();
        // Si Mercado Pago falla: 502 y no se guarda nada.
        MercadoPagoClient.Preferencia preferencia =
                mercadoPagoClient.crearPreferencia(inscripcionId, titulo, inscripcion.precio());
        Pago pago = new Pago(inscripcionId, keycloakId, inscripcion.precio(), preferencia.id(),
                preferencia.initPoint(), OffsetDateTime.now());
        return PagoResponse.desde(pagoRepository.save(pago));
    }

    /** RN20: el administrador ve cualquiera; el ciclista, solo los propios. */
    @Transactional(readOnly = true)
    public PagoResponse obtener(Long id, String keycloakId, boolean esAdmin) {
        Pago pago = pagoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el pago " + id));
        if (!esAdmin && !pago.esDe(keycloakId)) {
            throw new AccessDeniedException("El pago " + id + " es de otro ciclista");
        }
        return PagoResponse.desde(pago);
    }

    /** F07: aviso de Mercado Pago. Trae solo el tipo y el id del pago; todo lo demás se consulta. */
    public void procesarWebhook(String tipo, String mpPaymentId) {
        if (!"payment".equals(tipo) || mpPaymentId == null) {
            log.info("Webhook ignorado: tipo {} id {}", tipo, mpPaymentId);
            return;
        }
        // RN07: no se confía en el cuerpo del aviso: se consulta el pago a Mercado Pago.
        Optional<MercadoPagoClient.PagoMp> consultado = mercadoPagoClient.consultarPago(mpPaymentId);
        if (consultado.isEmpty()) {
            log.warn("Webhook de un pago que Mercado Pago no conoce: {}. Se ignora", mpPaymentId);
            return;
        }
        MercadoPagoClient.PagoMp pagoMp = consultado.get();
        Optional<Pago> nuestro = inscripcionDe(pagoMp).flatMap(pagoRepository::findFirstByInscripcionIdOrderByIdDesc);
        if (nuestro.isEmpty()) {
            log.warn("Pago {} de Mercado Pago sin cobro registrado (external_reference {}). Se ignora",
                    mpPaymentId, pagoMp.externalReference());
            return;
        }
        Pago pago = nuestro.get();
        // RN07: idempotente. Un aviso repetido de un pago ya aprobado no cambia nada.
        if (pago.getEstado() == EstadoPago.APROBADO) {
            log.info("Webhook repetido del pago {}: ya estaba APROBADO", mpPaymentId);
            return;
        }
        switch (pagoMp.status()) {
            case "approved" -> {
                pago.aprobar(mpPaymentId, OffsetDateTime.now());
                log.info("Pago {} APROBADO (inscripción {})", pago.getId(), pago.getInscripcionId());
                avisarAprobado(pago);
            }
            case "rejected", "cancelled" -> {
                pago.rechazar(mpPaymentId, OffsetDateTime.now());
                log.info("Pago {} RECHAZADO (inscripción {}); el ciclista puede reintentar",
                        pago.getId(), pago.getInscripcionId());
            }
            default -> log.info("Pago {} todavía en proceso en Mercado Pago ({})", mpPaymentId, pagoMp.status());
        }
    }

    /** F07: reintenta cada 30 s (configurable) los avisos a ms-inscripciones que fallaron. Idempotente. */
    @Scheduled(fixedDelayString = "${pagos.aviso-frecuencia}")
    public void reintentarAvisos() {
        pagoRepository.findByAvisoPendienteTrue().forEach(this::avisarAprobado);
    }

    private void avisarAprobado(Pago pago) {
        try {
            inscripcionesClient.confirmar(pago.getInscripcionId());
            pago.avisoEnviado();
        } catch (ConflictoException ex) {
            // RN08: la inscripción estaba VENCIDA o CANCELADA: no se reactiva y el pago queda para reembolso.
            pago.marcarParaReembolso();
            log.warn("Pago {} aprobado sobre la inscripción {} que ya no estaba pendiente: queda para reembolso",
                    pago.getId(), pago.getInscripcionId());
        } catch (ServicioNoDisponibleException ex) {
            log.warn("No se pudo avisar el pago {} a ms-inscripciones; se reintenta: {}", pago.getId(), ex.getMessage());
        }
    }

    private static Optional<Long> inscripcionDe(MercadoPagoClient.PagoMp pagoMp) {
        try {
            return Optional.of(Long.valueOf(pagoMp.externalReference()));
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
    }
}
