package ar.edu.utnfc.backend.inscripciones.repository;

import ar.edu.utnfc.backend.inscripciones.entity.Ciclista;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CiclistaRepository extends JpaRepository<Ciclista, Long> {

    Optional<Ciclista> findByKeycloakId(String keycloakId);

    boolean existsByKeycloakId(String keycloakId);

    Optional<Ciclista> findByDocumento(String documento);

    List<Ciclista> findAllByOrderByApellidoAscNombreAsc();
}
