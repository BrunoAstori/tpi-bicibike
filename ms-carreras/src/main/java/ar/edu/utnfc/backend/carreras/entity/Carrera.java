package ar.edu.utnfc.backend.carreras.entity;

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

@Entity
public class Carrera {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "circuito_id")
    private Circuito circuito;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precio;

    @Column(nullable = false)
    private int tiempoLimiteMin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EstadoCarrera estado = EstadoCarrera.BORRADOR;

    protected Carrera() {
    }

    public Carrera(Circuito circuito, String nombre, LocalDate fecha, BigDecimal precio, int tiempoLimiteMin) {
        modificar(circuito, nombre, fecha, precio, tiempoLimiteMin);
    }

    public void modificar(Circuito circuito, String nombre, LocalDate fecha, BigDecimal precio, int tiempoLimiteMin) {
        this.circuito = circuito;
        this.nombre = nombre;
        this.fecha = fecha;
        this.precio = precio;
        this.tiempoLimiteMin = tiempoLimiteMin;
    }

    public boolean esBorrador() {
        return estado == EstadoCarrera.BORRADOR;
    }

    public Long getId() {
        return id;
    }

    public Circuito getCircuito() {
        return circuito;
    }

    public String getNombre() {
        return nombre;
    }

    public LocalDate getFecha() {
        return fecha;
    }

    public BigDecimal getPrecio() {
        return precio;
    }

    public int getTiempoLimiteMin() {
        return tiempoLimiteMin;
    }

    public EstadoCarrera getEstado() {
        return estado;
    }

    public void setEstado(EstadoCarrera estado) {
        this.estado = estado;
    }
}
