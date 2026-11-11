package ar.edu.utnfc.backend.carreras.service;

import ar.edu.utnfc.backend.carreras.dto.CategoriaRequest;
import ar.edu.utnfc.backend.carreras.dto.CategoriaResponse;
import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.Categoria;
import ar.edu.utnfc.backend.carreras.repository.CategoriaRepository;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CategoriaService {

    private final CategoriaRepository categoriaRepository;
    private final CarreraService carreraService;

    public CategoriaService(CategoriaRepository categoriaRepository, CarreraService carreraService) {
        this.categoriaRepository = categoriaRepository;
        this.carreraService = carreraService;
    }

    public CategoriaResponse crear(Long carreraId, CategoriaRequest request) {
        Carrera carrera = carreraService.buscar(carreraId);
        validarSinSuperposicion(carreraId, null, request);
        Categoria categoria = new Categoria(carrera, request.nombre(), request.genero(), request.edadMin(),
                request.edadMax(), request.dorsalDesde(), request.dorsalHasta());
        return CategoriaResponse.desde(categoriaRepository.save(categoria));
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponse> listar(Long carreraId) {
        carreraService.buscar(carreraId);
        return categoriaRepository.findByCarreraIdOrderById(carreraId).stream().map(CategoriaResponse::desde).toList();
    }

    public CategoriaResponse modificar(Long carreraId, Long categoriaId, CategoriaRequest request) {
        carreraService.buscarBorrador(carreraId);
        Categoria categoria = buscarDeCarrera(carreraId, categoriaId);
        validarSinSuperposicion(carreraId, categoriaId, request);
        categoria.modificar(request.nombre(), request.genero(), request.edadMin(), request.edadMax(),
                request.dorsalDesde(), request.dorsalHasta());
        return CategoriaResponse.desde(categoria);
    }

    public void eliminar(Long carreraId, Long categoriaId) {
        carreraService.buscarBorrador(carreraId);
        categoriaRepository.delete(buscarDeCarrera(carreraId, categoriaId));
    }

    /** Busca una categoría y verifica que sea de la carrera indicada en la URL. */
    Categoria buscarDeCarrera(Long carreraId, Long categoriaId) {
        return categoriaRepository.findById(categoriaId)
                .filter(c -> c.getCarrera().getId().equals(carreraId))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe la categoría " + categoriaId + " en la carrera " + carreraId));
    }

    // D22: dos categorías del mismo género no pueden cubrir la misma edad en una carrera,
    // porque RN04 no podría elegir una sola al inscribir. Al modificar, se excluye la propia categoría.
    private void validarSinSuperposicion(Long carreraId, Long categoriaIdExcluida, CategoriaRequest request) {
        for (Categoria otra : categoriaRepository.findByCarreraIdOrderById(carreraId)) {
            boolean esLaMisma = categoriaIdExcluida != null && categoriaIdExcluida.equals(otra.getId());
            if (!esLaMisma && otra.seSuperponeCon(request.genero(), request.edadMin(), request.edadMax())) {
                throw new ReglaDeNegocioException("El rango de edad " + request.edadMin() + "-" + request.edadMax()
                        + " se superpone con la categoría " + otra.getNombre() + " (" + otra.getEdadMin() + "-"
                        + otra.getEdadMax() + ") del mismo género");
            }
        }
    }
}
