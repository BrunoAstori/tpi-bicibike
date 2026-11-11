package ar.edu.utnfc.backend.carreras.service;

import ar.edu.utnfc.backend.carreras.dto.TandaRequest;
import ar.edu.utnfc.backend.carreras.dto.TandaResponse;
import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.Categoria;
import ar.edu.utnfc.backend.carreras.entity.Tanda;
import ar.edu.utnfc.backend.carreras.repository.CategoriaRepository;
import ar.edu.utnfc.backend.carreras.repository.TandaRepository;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TandaService {

    private final TandaRepository tandaRepository;
    private final CategoriaRepository categoriaRepository;
    private final CarreraService carreraService;

    public TandaService(TandaRepository tandaRepository, CategoriaRepository categoriaRepository,
            CarreraService carreraService) {
        this.tandaRepository = tandaRepository;
        this.categoriaRepository = categoriaRepository;
        this.carreraService = carreraService;
    }

    /** El número de tanda se asigna solo: 1, 2, 3... dentro de la carrera. */
    public TandaResponse crear(Long carreraId, TandaRequest request) {
        Carrera carrera = carreraService.buscar(carreraId);
        int numero = (int) tandaRepository.countByCarreraId(carreraId) + 1;
        Tanda tanda = tandaRepository.save(new Tanda(carrera, numero, request.horaLargada()));
        asignarCategorias(tanda, request.categoriaIds());
        return respuesta(tanda);
    }

    @Transactional(readOnly = true)
    public List<TandaResponse> listar(Long carreraId) {
        carreraService.buscar(carreraId);
        return tandaRepository.findByCarreraIdOrderByNumero(carreraId).stream().map(this::respuesta).toList();
    }

    /** Cambia la hora y reemplaza las categorías: las que no vienen en la lista quedan sin tanda. */
    public TandaResponse modificar(Long carreraId, Long tandaId, TandaRequest request) {
        carreraService.buscar(carreraId);
        Tanda tanda = tandaRepository.findById(tandaId)
                .filter(t -> t.getCarrera().getId().equals(carreraId))
                .orElseThrow(() -> new RecursoNoEncontradoException(
                        "No existe la tanda " + tandaId + " en la carrera " + carreraId));
        tanda.setHoraLargada(request.horaLargada());
        categoriaRepository.findByTandaIdOrderById(tandaId).forEach(c -> c.setTanda(null));
        asignarCategorias(tanda, request.categoriaIds());
        return respuesta(tanda);
    }

    /** Cada categoría larga en una sola tanda: si estaba en otra, pasa a esta. */
    private void asignarCategorias(Tanda tanda, List<Long> categoriaIds) {
        Long carreraId = tanda.getCarrera().getId();
        for (Long categoriaId : categoriaIds) {
            Categoria categoria = categoriaRepository.findById(categoriaId)
                    .filter(c -> c.getCarrera().getId().equals(carreraId))
                    .orElseThrow(() -> new ReglaDeNegocioException(
                            "La categoría " + categoriaId + " no pertenece a la carrera " + carreraId));
            categoria.setTanda(tanda);
        }
    }

    private TandaResponse respuesta(Tanda tanda) {
        List<Long> categoriaIds = categoriaRepository.findByTandaIdOrderById(tanda.getId()).stream()
                .map(Categoria::getId).toList();
        return new TandaResponse(tanda.getId(), tanda.getCarrera().getId(), tanda.getNumero(), tanda.getHoraLargada(),
                categoriaIds);
    }
}
