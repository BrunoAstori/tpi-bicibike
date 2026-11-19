package ar.edu.utnfc.backend.resultados.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Copia de un inscripto confirmado (padrón de ms-inscripciones), tomada al abrir el cronometraje.
 * ciclistaId e inscripcionId son referencias lógicas a db-inscripciones (sin FK).
 */
@Entity
@Table(uniqueConstraints = {
        @UniqueConstraint(columnNames = {"carrera_id", "ciclista_id"}),
        @UniqueConstraint(columnNames = {"carrera_id", "dorsal"})})
public class Participante {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "carrera_id", nullable = false)
    private Long carreraId;

    @Column(name = "ciclista_id", nullable = false)
    private Long ciclistaId;

    /** sub del token del ciclista: RN20, para que vea solo sus resultados (/api/resultados/mios). */
    private String keycloakId;

    @Column(nullable = false)
    private Long inscripcionId;

    @Column(nullable = false)
    private int dorsal;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private Long categoriaId;

    @Column(nullable = false)
    private String categoriaNombre;

    @Column(nullable = false)
    private LocalDate fechaCarrera;

    /** Hora oficial de largada de su tanda: RN15, se usa si falta la lectura de salida. */
    @Column(nullable = false)
    private OffsetDateTime largada;

    protected Participante() {
    }

    public Participante(Long carreraId, Long ciclistaId, String keycloakId, Long inscripcionId, int dorsal, String nombre,
            Long categoriaId, String categoriaNombre, LocalDate fechaCarrera, OffsetDateTime largada) {
        this.carreraId = carreraId;
        this.ciclistaId = ciclistaId;
        this.keycloakId = keycloakId;
        this.inscripcionId = inscripcionId;
        this.dorsal = dorsal;
        this.nombre = nombre;
        this.categoriaId = categoriaId;
        this.categoriaNombre = categoriaNombre;
        this.fechaCarrera = fechaCarrera;
        this.largada = largada;
    }

    public Long getId() {
        return id;
    }

    public Long getCarreraId() {
        return carreraId;
    }

    public Long getCiclistaId() {
        return ciclistaId;
    }

    public int getDorsal() {
        return dorsal;
    }

    public String getNombre() {
        return nombre;
    }

    public Long getCategoriaId() {
        return categoriaId;
    }

    public String getCategoriaNombre() {
        return categoriaNombre;
    }

    public OffsetDateTime getLargada() {
        return largada;
    }
}
