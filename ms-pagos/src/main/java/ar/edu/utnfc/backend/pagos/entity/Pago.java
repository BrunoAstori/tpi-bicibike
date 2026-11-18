package ar.edu.utnfc.backend.pagos.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Cobro de una inscripción con Mercado Pago. inscripcionId es una referencia lógica a db-inscripciones (sin FK). */
@Entity
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long inscripcionId;

    /** Dueño del pago (sub del token): RN20, el ciclista solo ve los propios. */
    @Column(nullable = false)
    private String ciclistaKeycloakId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoPago estado = EstadoPago.PENDIENTE;

    private String mpPreferenceId;

    /** RN07: un pago de Mercado Pago se registra una sola vez. */
    @Column(unique = true)
    private String mpPaymentId;

    @Column(length = 500)
    private String linkPago;

    @Column(nullable = false)
    private OffsetDateTime fechaCreacion;

    private OffsetDateTime fechaActualizacion;

    /** F07: el pago está aprobado pero ms-inscripciones todavía no confirmó la inscripción (se reintenta). */
    private boolean avisoPendiente;

    /** RN08: se aprobó un pago de una inscripción que ya no estaba PENDIENTE_PAGO; hay que devolverlo. */
    private boolean paraReembolso;

    protected Pago() {
    }

    public Pago(Long inscripcionId, String ciclistaKeycloakId, BigDecimal monto, String mpPreferenceId,
            String linkPago, OffsetDateTime fechaCreacion) {
        this.inscripcionId = inscripcionId;
        this.ciclistaKeycloakId = ciclistaKeycloakId;
        this.monto = monto;
        this.mpPreferenceId = mpPreferenceId;
        this.linkPago = linkPago;
        this.fechaCreacion = fechaCreacion;
    }

    /** RN07: PENDIENTE (o RECHAZADO, si el ciclista reintentó) → APROBADO; queda pendiente avisar a ms-inscripciones. */
    public void aprobar(String mpPaymentId, OffsetDateTime ahora) {
        this.estado = EstadoPago.APROBADO;
        this.mpPaymentId = mpPaymentId;
        this.fechaActualizacion = ahora;
        this.avisoPendiente = true;
    }

    /** RN07: PENDIENTE → RECHAZADO; el ciclista puede reintentar en el mismo checkout. */
    public void rechazar(String mpPaymentId, OffsetDateTime ahora) {
        this.estado = EstadoPago.RECHAZADO;
        this.mpPaymentId = mpPaymentId;
        this.fechaActualizacion = ahora;
    }

    public void avisoEnviado() {
        this.avisoPendiente = false;
    }

    public void marcarParaReembolso() {
        this.avisoPendiente = false;
        this.paraReembolso = true;
    }

    public boolean esDe(String keycloakId) {
        return ciclistaKeycloakId.equals(keycloakId);
    }

    public Long getId() {
        return id;
    }

    public Long getInscripcionId() {
        return inscripcionId;
    }

    public BigDecimal getMonto() {
        return monto;
    }

    public EstadoPago getEstado() {
        return estado;
    }

    public String getMpPaymentId() {
        return mpPaymentId;
    }

    public String getLinkPago() {
        return linkPago;
    }

    public OffsetDateTime getFechaCreacion() {
        return fechaCreacion;
    }

    public OffsetDateTime getFechaActualizacion() {
        return fechaActualizacion;
    }

    public boolean isAvisoPendiente() {
        return avisoPendiente;
    }

    public boolean isParaReembolso() {
        return paraReembolso;
    }
}
