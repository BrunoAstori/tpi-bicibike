package ar.edu.utnfc.backend.carreras.repository;

import ar.edu.utnfc.backend.carreras.entity.Categoria;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

    List<Categoria> findByCarreraIdOrderById(Long carreraId);

    List<Categoria> findByTandaIdOrderById(Long tandaId);
}
