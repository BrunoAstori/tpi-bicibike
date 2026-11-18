package ar.edu.utnfc.backend.resultados.entity;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import java.time.LocalDate;

/**
 * Cronometraje de una carrera. La clave es el id de la carrera de ms-carreras (referencia lógica, sin FK).
 * Fecha, distancia y tiempo límite son copias tomadas al abrirlo (docs/05, decisión 3).
 */
@Entity
public class Cronometraje {

    @Id
    private Long carreraId;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private double distanciaKm;

    @Column(nullable = false)
    private int tiempoLimiteMin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCronometraje estado = EstadoCronometraje.ABIERTO;

    protected Cronometraje() {
    }

    public Cronometraje(Long carreraId, LocalDate fecha, double distanciaKm, int tiempoLimiteMin) {
        this.carreraId = carreraId;
        this.fecha = fecha;
        this.distanciaKm = distanciaKm;
        this.tiempoLimiteMin = tiempoLimiteMin;
    }

    public void verificarAbierto() {
        if (estado != EstadoCronometraje.ABIERTO) {
            throw new ConflictoException("El cronometraje de la carrera " + carreraId + " está " + estado);
        }
    }

    public void verificarCerrado() {
        if (estado != EstadoCronometraje.CERRADO) {
            throw new ConflictoException("El cronometraje de la carrera " + carreraId + " está " + estado
                    + ": tiene que estar CERRADO");
        }
    }

    public void cerrar() {
        verificarAbierto();
        estado = EstadoCronometraje.CERRADO;
    }

    public void publicar() {
        verificarCerrado();
        estado = EstadoCronometraje.PUBLICADO;
    }

    public Long getCarreraId() {
        return carreraId;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public double getDistanciaKm() {
        return distanciaKm;
    }

    public int getTiempoLimiteMin() {
        return tiempoLimiteMin;
    }

    public EstadoCronometraje getEstado() {
        return estado;
    }
}
