package ar.edu.utnfc.backend.resultados.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;

/** RN19: fila de la clasificación oficial. Se guarda aparte y no se modifica después de publicada. */
@Entity
public class ResultadoPublicado {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long carreraId;

    @OneToOne(optional = false)
    @JoinColumn(name = "participante_id", unique = true)
    private Participante participante;

    /** Vacía para DNF. */
    private Integer posicion;

    private Long tiempoTotalSeg;

    private Long difAnteriorSeg;

    private Long difPrimeroSeg;

    /** CLASIFICADO o DNF. */
    @Column(nullable = false)
    private String condicion;

    protected ResultadoPublicado() {
    }

    public ResultadoPublicado(Long carreraId, Participante participante, Integer posicion, Long tiempoTotalSeg,
            Long difAnteriorSeg, Long difPrimeroSeg, String condicion) {
        this.carreraId = carreraId;
        this.participante = participante;
        this.posicion = posicion;
        this.tiempoTotalSeg = tiempoTotalSeg;
        this.difAnteriorSeg = difAnteriorSeg;
        this.difPrimeroSeg = difPrimeroSeg;
        this.condicion = condicion;
    }

    public Long getCarreraId() {
        return carreraId;
    }

    public Participante getParticipante() {
        return participante;
    }

    public Integer getPosicion() {
        return posicion;
    }

    public Long getTiempoTotalSeg() {
        return tiempoTotalSeg;
    }

    public Long getDifAnteriorSeg() {
        return difAnteriorSeg;
    }

    public Long getDifPrimeroSeg() {
        return difPrimeroSeg;
    }

    public String getCondicion() {
        return condicion;
    }
}
