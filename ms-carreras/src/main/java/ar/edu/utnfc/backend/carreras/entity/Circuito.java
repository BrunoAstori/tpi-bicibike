package ar.edu.utnfc.backend.carreras.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Circuito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private double distanciaKm;

    /** Geometría del recorrido devuelta por OSRM (polyline codificada). */
    @Column(nullable = false, columnDefinition = "text")
    private String trazado;

    @Column(nullable = false)
    private OffsetDateTime fechaTrazado;

    // Los puntos son parte del circuito: se guardan y se borran con él.
    @OneToMany(mappedBy = "circuito", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("orden")
    private List<PuntoControl> puntos = new ArrayList<>();

    protected Circuito() {
    }

    public Circuito(String nombre) {
        this.nombre = nombre;
    }

    public void agregarPunto(TipoPunto tipo, int orden, double latitud, double longitud) {
        puntos.add(new PuntoControl(this, orden, tipo, latitud, longitud));
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public double getDistanciaKm() {
        return distanciaKm;
    }

    public void setDistanciaKm(double distanciaKm) {
        this.distanciaKm = distanciaKm;
    }

    public String getTrazado() {
        return trazado;
    }

    public void setTrazado(String trazado) {
        this.trazado = trazado;
    }

    public OffsetDateTime getFechaTrazado() {
        return fechaTrazado;
    }

    public void setFechaTrazado(OffsetDateTime fechaTrazado) {
        this.fechaTrazado = fechaTrazado;
    }

    public List<PuntoControl> getPuntos() {
        return puntos;
    }
}
