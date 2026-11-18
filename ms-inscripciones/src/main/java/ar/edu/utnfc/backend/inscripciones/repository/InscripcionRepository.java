package ar.edu.utnfc.backend.inscripciones.repository;

import ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion;
import ar.edu.utnfc.backend.inscripciones.entity.Inscripcion;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long> {

    /** RN03: ¿el ciclista ya tiene una inscripción activa en la carrera? */
    boolean existsByCarreraIdAndCiclistaIdAndEstadoIn(Long carreraId, Long ciclistaId,
            Collection<EstadoInscripcion> estados);

    /** RN05: dorsales tomados en la carrera. Los de inscripciones vencidas o canceladas quedan libres. */
    @Query("select i.dorsal from Inscripcion i where i.carreraId = :carreraId and i.estado in :estados")
    List<Integer> findDorsales(Long carreraId, Collection<EstadoInscripcion> estados);

    /** RN06: impagas cuyo plazo ya pasó. */
    List<Inscripcion> findByEstadoAndVenceEnBefore(EstadoInscripcion estado, OffsetDateTime momento);

    List<Inscripcion> findByCiclistaKeycloakIdOrderByFechaInscripcionDesc(String keycloakId);

    List<Inscripcion> findByCarreraIdOrderByDorsal(Long carreraId);

    List<Inscripcion> findByCarreraIdAndEstadoOrderByDorsal(Long carreraId, EstadoInscripcion estado);

    /** RN11 (ms-resultados): inscripciones del ciclista en carreras de esa fecha con ese estado. */
    List<Inscripcion> findByCiclistaIdAndFechaCarreraAndEstado(Long ciclistaId, LocalDate fecha,
            EstadoInscripcion estado);
}
