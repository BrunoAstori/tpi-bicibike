package ar.edu.utnfc.backend.resultados.repository;

import ar.edu.utnfc.backend.resultados.entity.Cronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoCronometraje;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CronometrajeRepository extends JpaRepository<Cronometraje, Long> {

    /** RN17: cronometrajes abiertos, para cerrar los que pasaron el tiempo límite. */
    List<Cronometraje> findByEstado(EstadoCronometraje estado);
}
