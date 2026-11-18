package ar.edu.utnfc.backend.pagos.repository;

import ar.edu.utnfc.backend.pagos.entity.EstadoPago;
import ar.edu.utnfc.backend.pagos.entity.Pago;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PagoRepository extends JpaRepository<Pago, Long> {

    /** Si la inscripción ya tiene un cobro pendiente, se devuelve el mismo enlace en vez de crear otro. */
    Optional<Pago> findFirstByInscripcionIdAndEstadoOrderByIdDesc(Long inscripcionId, EstadoPago estado);

    /** RN07: el aviso de Mercado Pago trae la inscripción en external_reference; se toma su último cobro. */
    Optional<Pago> findFirstByInscripcionIdOrderByIdDesc(Long inscripcionId);

    /** F07: pagos aprobados cuyo aviso a ms-inscripciones falló. */
    List<Pago> findByAvisoPendienteTrue();
}
