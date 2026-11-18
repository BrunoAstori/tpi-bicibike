package ar.edu.utnfc.backend.resultados.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/** Copia de un punto de control del circuito (ms-carreras), tomada al abrir el cronometraje. */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"carrera_id", "orden"}))
public class PuntoControlCopia {

    private static final double RADIO_TIERRA_METROS = 6_371_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "carrera_id", nullable = false)
    private Long carreraId;

    @Column(nullable = false)
    private int orden;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoPunto tipo;

    @Column(nullable = false)
    private double latitud;

    @Column(nullable = false)
    private double longitud;

    protected PuntoControlCopia() {
    }

    public PuntoControlCopia(Long carreraId, int orden, TipoPunto tipo, double latitud, double longitud) {
        this.carreraId = carreraId;
        this.orden = orden;
        this.tipo = tipo;
        this.latitud = latitud;
        this.longitud = longitud;
    }

    /** RN12: distancia en metros a una coordenada (fórmula de haversine, la Tierra como esfera). */
    public double distanciaMetros(double lat, double lon) {
        double dLat = Math.toRadians(lat - latitud);
        double dLon = Math.toRadians(lon - longitud);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(latitud)) * Math.cos(Math.toRadians(lat)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * RADIO_TIERRA_METROS * Math.asin(Math.sqrt(a));
    }

    /** RN13: salida y llegada en el mismo lugar (circuito cerrado). */
    public boolean mismoLugarQue(PuntoControlCopia otro) {
        return latitud == otro.latitud && longitud == otro.longitud;
    }

    public int getOrden() {
        return orden;
    }

    public TipoPunto getTipo() {
        return tipo;
    }
}
