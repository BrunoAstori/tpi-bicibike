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

@Entity
public class Categoria {

    /** Edad máxima que significa "sin tope", como en 60+ o 45+. */
    public static final int SIN_TOPE = 99;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "carrera_id")
    private Carrera carrera;

    /** Se asigna al crear o modificar una tanda; puede quedar vacía mientras la carrera es borrador. */
    @ManyToOne
    @JoinColumn(name = "tanda_id")
    private Tanda tanda;

    @Column(nullable = false)
    private String nombre;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 1)
    private Genero genero;

    @Column(nullable = false)
    private int edadMin;

    @Column(nullable = false)
    private int edadMax;

    @Column(nullable = false)
    private int dorsalDesde;

    @Column(nullable = false)
    private int dorsalHasta;

    protected Categoria() {
    }

    public Categoria(Carrera carrera, String nombre, Genero genero, int edadMin, int edadMax, int dorsalDesde,
            int dorsalHasta) {
        this.carrera = carrera;
        modificar(nombre, genero, edadMin, edadMax, dorsalDesde, dorsalHasta);
    }

    public void modificar(String nombre, Genero genero, int edadMin, int edadMax, int dorsalDesde, int dorsalHasta) {
        this.nombre = nombre;
        this.genero = genero;
        this.edadMin = edadMin;
        this.edadMax = edadMax;
        this.dorsalDesde = dorsalDesde;
        this.dorsalHasta = dorsalHasta;
    }

    /** D22: dos rangos [a, b] y [c, d] se superponen si a <= d y c <= b. */
    public boolean seSuperponeCon(Genero otroGenero, int otraEdadMin, int otraEdadMax) {
        return genero == otroGenero && edadMin <= otraEdadMax && otraEdadMin <= edadMax;
    }

    public Long getId() {
        return id;
    }

    public Carrera getCarrera() {
        return carrera;
    }

    public Tanda getTanda() {
        return tanda;
    }

    public void setTanda(Tanda tanda) {
        this.tanda = tanda;
    }

    public String getNombre() {
        return nombre;
    }

    public Genero getGenero() {
        return genero;
    }

    public int getEdadMin() {
        return edadMin;
    }

    public int getEdadMax() {
        return edadMax;
    }

    public int getDorsalDesde() {
        return dorsalDesde;
    }

    public int getDorsalHasta() {
        return dorsalHasta;
    }
}
