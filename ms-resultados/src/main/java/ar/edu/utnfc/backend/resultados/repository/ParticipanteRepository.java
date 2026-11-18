package ar.edu.utnfc.backend.resultados.repository;

import ar.edu.utnfc.backend.resultados.entity.Participante;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipanteRepository extends JpaRepository<Participante, Long> {

    /** RN11: el ciclista en los padrones copiados de carreras de esa fecha. */
    List<Participante> findByCiclistaIdAndFechaCarrera(Long ciclistaId, LocalDate fecha);

    boolean existsByCarreraIdAndCiclistaId(Long carreraId, Long ciclistaId);

    List<Participante> findByCarreraId(Long carreraId);
}
