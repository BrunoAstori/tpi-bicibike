package ar.edu.utnfc.backend.carreras.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalTime;

/** Grupo de categorías que larga a la misma hora, el día de la carrera. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"carrera_id", "numero"}))
public class Tanda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "carrera_id")
    private Carrera carrera;

    @Column(nullable = false)
    private int numero;

    @Column(nullable = false)
    private LocalTime horaLargada;

    protected Tanda() {
    }

    public Tanda(Carrera carrera, int numero, LocalTime horaLargada) {
        this.carrera = carrera;
        this.numero = numero;
        this.horaLargada = horaLargada;
    }

    public Long getId() {
        return id;
    }

    public Carrera getCarrera() {
        return carrera;
    }

    public int getNumero() {
        return numero;
    }

    public LocalTime getHoraLargada() {
        return horaLargada;
    }

    public void setHoraLargada(LocalTime horaLargada) {
        this.horaLargada = horaLargada;
    }
}
