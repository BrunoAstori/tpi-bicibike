package ar.edu.utnfc.backend.resultados.repository;

import ar.edu.utnfc.backend.resultados.entity.ResultadoPublicado;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResultadoPublicadoRepository extends JpaRepository<ResultadoPublicado, Long> {

    List<ResultadoPublicado> findByCarreraIdOrderById(Long carreraId);
}
