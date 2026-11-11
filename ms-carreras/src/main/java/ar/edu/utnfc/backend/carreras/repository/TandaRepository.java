package ar.edu.utnfc.backend.carreras.repository;

import ar.edu.utnfc.backend.carreras.entity.Tanda;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TandaRepository extends JpaRepository<Tanda, Long> {

    List<Tanda> findByCarreraIdOrderByNumero(Long carreraId);

    long countByCarreraId(Long carreraId);
}
