package ar.edu.utnfc.backend.carreras.repository;

import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CarreraRepository extends JpaRepository<Carrera, Long> {

    List<Carrera> findByEstadoOrderByFecha(EstadoCarrera estado);

    List<Carrera> findByEstadoAndFecha(EstadoCarrera estado, LocalDate fecha);

    boolean existsByCircuitoIdAndEstado(Long circuitoId, EstadoCarrera estado);
}
