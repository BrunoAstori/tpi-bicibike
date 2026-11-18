package ar.edu.utnfc.backend.resultados.entity;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

/** Tiempo de un participante: uno solo por participante. Transiciones en docs/02, "Tiempo del ciclista". */
@Entity
public class Tiempo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "participante_id", unique = true)
    private Participante participante;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoTiempo estado;

    private OffsetDateTime salida;

    private OffsetDateTime llegada;

    private Long tiempoTotalSeg;

    private Double velocidadKmh;

    /** Inconsistencias detectadas (RN14–RN16), separadas por "; ". */
    @Column(length = 1000)
    private String observaciones;

    /** F15: qué decidió el administrador y por qué. */
    @Column(length = 500)
    private String revision;

    protected Tiempo() {
    }

    public Tiempo(Participante participante, EstadoTiempo estado) {
        this.participante = participante;
        this.estado = estado;
    }

    /**
     * RN15 y RN16: tiempo total = llegada − salida; velocidad = distancia / tiempo. Queda VALIDADO si no hay
     * inconsistencias; si hay alguna (las que trae o la velocidad fuera de rango), EN_REVISION.
     */
    public void registrarLlegada(OffsetDateTime salida, OffsetDateTime llegada, double distanciaKm,
            List<String> inconsistencias, double velocidadMinima, double velocidadMaxima) {
        List<String> problemas = new ArrayList<>(inconsistencias);
        calcular(salida, llegada, distanciaKm);
        if (velocidadKmh < velocidadMinima || velocidadKmh > velocidadMaxima) {
            problemas.add(String.format("Velocidad promedio %.1f km/h fuera del rango %.0f–%.0f km/h",
                    velocidadKmh, velocidadMinima, velocidadMaxima));
        }
        observaciones = String.join("; ", problemas);
        estado = problemas.isEmpty() ? EstadoTiempo.VALIDADO : EstadoTiempo.EN_REVISION;
    }

    /** RN17: al cerrar el cronometraje, con salida y sin llegada. */
    public void marcarDnf() {
        estado = EstadoTiempo.DNF;
    }

    /** F15: el administrador da por bueno el tiempo calculado. */
    public void validar(String motivo) {
        verificarEnRevision();
        estado = EstadoTiempo.VALIDADO;
        revision = "Validado: " + motivo;
    }

    /** F15: el administrador corrige la salida y/o la llegada; se recalcula y queda VALIDADO. */
    public void corregir(OffsetDateTime nuevaSalida, OffsetDateTime nuevaLlegada, double distanciaKm, String motivo) {
        verificarEnRevision();
        calcular(nuevaSalida != null ? nuevaSalida : salida, nuevaLlegada != null ? nuevaLlegada : llegada,
                distanciaKm);
        estado = EstadoTiempo.VALIDADO;
        revision = "Corregido: " + motivo;
    }

    /** F15: el administrador descarta el tiempo; en la clasificación figura como DNF. */
    public void descartar(String motivo) {
        verificarEnRevision();
        estado = EstadoTiempo.DESCARTADO;
        revision = "Descartado: " + motivo;
    }

    private void calcular(OffsetDateTime salida, OffsetDateTime llegada, double distanciaKm) {
        this.salida = salida;
        this.llegada = llegada;
        this.tiempoTotalSeg = Duration.between(salida, llegada).toSeconds();
        // Un tiempo de 0 o negativo da velocidad 0: queda fuera de rango y va a revisión.
        this.velocidadKmh = tiempoTotalSeg > 0 ? distanciaKm / (tiempoTotalSeg / 3600.0) : 0;
    }

    private void verificarEnRevision() {
        if (estado != EstadoTiempo.EN_REVISION) {
            throw new ConflictoException("El tiempo " + id + " está " + estado + ": solo se revisa uno EN_REVISION");
        }
    }

    public Long getId() {
        return id;
    }

    public Participante getParticipante() {
        return participante;
    }

    public EstadoTiempo getEstado() {
        return estado;
    }

    public OffsetDateTime getSalida() {
        return salida;
    }

    public OffsetDateTime getLlegada() {
        return llegada;
    }

    public Long getTiempoTotalSeg() {
        return tiempoTotalSeg;
    }

    public Double getVelocidadKmh() {
        return velocidadKmh;
    }

    public String getObservaciones() {
        return observaciones;
    }

    public String getRevision() {
        return revision;
    }
}
