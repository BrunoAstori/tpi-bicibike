package ar.edu.utnfc.backend.inscripciones.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Inscripción de un ciclista en una carrera. carreraId, categoriaId y pagoId son referencias lógicas a otras bases
 * (sin FK). Nombre de la categoría, fecha, largada y precio se copian al inscribir (docs/05, decisión 3).
 * Los índices únicos parciales (una activa por ciclista y carrera, dorsal único) están en data.sql.
 */
@Entity
public class Inscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "ciclista_id")
    private Ciclista ciclista;

    @Column(nullable = false)
    private Long carreraId;

    @Column(nullable = false)
    private Long categoriaId;

    @Column(nullable = false)
    private String categoriaNombre;

    @Column(nullable = false)
    private LocalDate fechaCarrera;

    /** Fecha de la carrera + hora de largada de la tanda de la categoría. */
    @Column(nullable = false)
    private OffsetDateTime largada;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false)
    private int dorsal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoInscripcion estado = EstadoInscripcion.PENDIENTE_PAGO;

    @Column(nullable = false)
    private OffsetDateTime fechaInscripcion;

    @Column(nullable = false)
    private OffsetDateTime venceEn;

    private Long pagoId;

    private OffsetDateTime fechaCancelacion;

    private Boolean conReembolso;

    protected Inscripcion() {
    }

    public Inscripcion(Ciclista ciclista, Long carreraId, Long categoriaId, String categoriaNombre,
            LocalDate fechaCarrera, OffsetDateTime largada, BigDecimal precio, int dorsal,
            OffsetDateTime fechaInscripcion, OffsetDateTime venceEn) {
        this.ciclista = ciclista;
        this.carreraId = carreraId;
        this.categoriaId = categoriaId;
        this.categoriaNombre = categoriaNombre;
        this.fechaCarrera = fechaCarrera;
        this.largada = largada;
        this.precio = precio;
        this.dorsal = dorsal;
        this.fechaInscripcion = fechaInscripcion;
        this.venceEn = venceEn;
    }

    // D19: la entidad no decide las transiciones, se las pide a su estado actual.

    public void confirmar() {
        estado = estado.confirmar();
    }

    public void vencer() {
        estado = estado.vencer();
    }

    /** RN09: reembolso total solo si estaba pagada y la cancelación llega con la anticipación mínima. */
    public void cancelar(boolean conAnticipacionParaReembolso, OffsetDateTime ahora) {
        EstadoInscripcion nuevo = estado.cancelar();   // lanza 409 si ya estaba VENCIDA o CANCELADA
        conReembolso = estado.pagada() && conAnticipacionParaReembolso;
        fechaCancelacion = ahora;
        estado = nuevo;
    }

    /** RN20: la inscripción es del ciclista dueño del token. */
    public boolean esDe(String keycloakId) {
        return ciclista.getKeycloakId().equals(keycloakId);
    }

    public Long getId() {
        return id;
    }

    public Ciclista getCiclista() {
        return ciclista;
    }

    public Long getCarreraId() {
        return carreraId;
    }

    public Long getCategoriaId() {
        return categoriaId;
    }

    public String getCategoriaNombre() {
        return categoriaNombre;
    }

    public LocalDate getFechaCarrera() {
        return fechaCarrera;
    }

    public OffsetDateTime getLargada() {
        return largada;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public int getDorsal() {
        return dorsal;
    }

    public EstadoInscripcion getEstado() {
        return estado;
    }

    public OffsetDateTime getFechaInscripcion() {
        return fechaInscripcion;
    }

    public OffsetDateTime getVenceEn() {
        return venceEn;
    }

    public Long getPagoId() {
        return pagoId;
    }

    public OffsetDateTime getFechaCancelacion() {
        return fechaCancelacion;
    }

    public Boolean getConReembolso() {
        return conReembolso;
    }
}
