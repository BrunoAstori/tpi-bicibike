package ar.edu.utnfc.backend.resultados.repository;

import ar.edu.utnfc.backend.resultados.entity.PuntoControlCopia;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PuntoControlCopiaRepository extends JpaRepository<PuntoControlCopia, Long> {

    List<PuntoControlCopia> findByCarreraIdOrderByOrden(Long carreraId);
}
