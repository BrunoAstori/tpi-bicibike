package ar.edu.utnfc.backend.resultados.repository;

import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TiempoRepository extends JpaRepository<Tiempo, Long> {

    Optional<Tiempo> findByParticipante(Participante participante);

    List<Tiempo> findByParticipanteCarreraIdOrderByParticipanteDorsal(Long carreraId);

    List<Tiempo> findByParticipanteCarreraIdAndEstadoOrderByParticipanteDorsal(Long carreraId, EstadoTiempo estado);

    /** RN19: ¿quedan tiempos EN_REVISION? */
    boolean existsByParticipanteCarreraIdAndEstado(Long carreraId, EstadoTiempo estado);
}
