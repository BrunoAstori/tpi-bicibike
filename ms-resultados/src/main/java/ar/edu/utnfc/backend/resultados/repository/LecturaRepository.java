package ar.edu.utnfc.backend.resultados.repository;

import ar.edu.utnfc.backend.resultados.entity.Lectura;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LecturaRepository extends JpaRepository<Lectura, Long> {

    List<Lectura> findByParticipanteOrderByMomento(Participante participante);

    List<Lectura> findByParticipanteCarreraIdOrderByParticipanteDorsalAscMomentoAsc(Long carreraId);

    List<Lectura> findByParticipanteCarreraIdAndParticipanteCiclistaIdOrderByMomento(Long carreraId, Long ciclistaId);
}
