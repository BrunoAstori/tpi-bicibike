package ar.edu.utnfc.backend.resultados.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.OffsetDateTime;

/** Lectura del chip ya asociada a un punto de control. RN14: una sola por participante y punto. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"participante_id", "punto_orden"}))
public class Lectura {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "participante_id")
    private Participante participante;

    @Column(name = "punto_orden", nullable = false)
    private int puntoOrden;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoPunto tipo;

    @Column(nullable = false)
    private double latitud;

    @Column(nullable = false)
    private double longitud;

    /** Hora que informa el chip. */
    @Column(nullable = false)
    private OffsetDateTime momento;

    @Column(nullable = false)
    private OffsetDateTime recibidaEn;

    /** RN14: llegó en un orden que no coincide con el de los puntos del circuito. */
    private boolean fueraDeOrden;

    protected Lectura() {
    }

    public Lectura(Participante participante, PuntoControlCopia punto, double latitud, double longitud,
            OffsetDateTime momento, OffsetDateTime recibidaEn, boolean fueraDeOrden) {
        this.participante = participante;
        this.puntoOrden = punto.getOrden();
        this.tipo = punto.getTipo();
        this.latitud = latitud;
        this.longitud = longitud;
        this.momento = momento;
        this.recibidaEn = recibidaEn;
        this.fueraDeOrden = fueraDeOrden;
    }

    public Long getId() {
        return id;
    }

    public Participante getParticipante() {
        return participante;
    }

    public int getPuntoOrden() {
        return puntoOrden;
    }

    public TipoPunto getTipo() {
        return tipo;
    }

    public OffsetDateTime getMomento() {
        return momento;
    }

    public boolean isFueraDeOrden() {
        return fueraDeOrden;
    }
}
