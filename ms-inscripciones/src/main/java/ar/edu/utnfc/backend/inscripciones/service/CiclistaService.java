package ar.edu.utnfc.backend.inscripciones.service;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.inscripciones.dto.CiclistaRequest;
import ar.edu.utnfc.backend.inscripciones.dto.CiclistaResponse;
import ar.edu.utnfc.backend.inscripciones.entity.Ciclista;
import ar.edu.utnfc.backend.inscripciones.repository.CiclistaRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F01: perfil del ciclista. El dueño se identifica siempre por el sub del token, nunca por un id de la URL. */
@Service
@Transactional
public class CiclistaService {

    private final CiclistaRepository ciclistaRepository;

    public CiclistaService(CiclistaRepository ciclistaRepository) {
        this.ciclistaRepository = ciclistaRepository;
    }

    public CiclistaResponse crear(String keycloakId, String email, CiclistaRequest request) {
        if (ciclistaRepository.existsByKeycloakId(keycloakId)) {
            throw new ConflictoException("El perfil ya existe; para cambiarlo use PUT /api/ciclistas/me");
        }
        Ciclista ciclista = new Ciclista(keycloakId, email);
        aplicar(ciclista, request);
        return CiclistaResponse.desde(ciclistaRepository.save(ciclista));
    }

    @Transactional(readOnly = true)
    public CiclistaResponse obtenerPropio(String keycloakId) {
        return CiclistaResponse.desde(buscarPorKeycloakId(keycloakId));
    }

    public CiclistaResponse modificarPropio(String keycloakId, CiclistaRequest request) {
        Ciclista ciclista = buscarPorKeycloakId(keycloakId);
        aplicar(ciclista, request);
        return CiclistaResponse.desde(ciclista);
    }

    @Transactional(readOnly = true)
    public List<CiclistaResponse> listar() {
        return ciclistaRepository.findAllByOrderByApellidoAscNombreAsc().stream().map(CiclistaResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public CiclistaResponse obtener(Long id) {
        return ciclistaRepository.findById(id).map(CiclistaResponse::desde)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el ciclista " + id));
    }

    private Ciclista buscarPorKeycloakId(String keycloakId) {
        return ciclistaRepository.findByKeycloakId(keycloakId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Todavía no completó su perfil (POST /api/ciclistas)"));
    }

    /** El documento es único: no puede estar cargado en el perfil de otro ciclista. */
    private void aplicar(Ciclista ciclista, CiclistaRequest request) {
        ciclistaRepository.findByDocumento(request.documento())
                .filter(otro -> !otro.getKeycloakId().equals(ciclista.getKeycloakId()))
                .ifPresent(otro -> {
                    throw new ConflictoException("El documento " + request.documento() + " ya está registrado");
                });
        ciclista.modificar(request.documento(), request.nombre(), request.apellido(), request.fechaNacimiento(),
                request.genero());
    }
}
