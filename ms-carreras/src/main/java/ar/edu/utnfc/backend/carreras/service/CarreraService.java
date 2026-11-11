package ar.edu.utnfc.backend.carreras.service;

import ar.edu.utnfc.backend.carreras.dto.CarreraRequest;
import ar.edu.utnfc.backend.carreras.dto.CarreraResponse;
import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.Categoria;
import ar.edu.utnfc.backend.carreras.entity.Circuito;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import ar.edu.utnfc.backend.carreras.repository.CarreraRepository;
import ar.edu.utnfc.backend.carreras.repository.CategoriaRepository;
import ar.edu.utnfc.backend.carreras.repository.CircuitoRepository;
import ar.edu.utnfc.backend.carreras.repository.TandaRepository;
import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CarreraService {

    private final CarreraRepository carreraRepository;
    private final CircuitoRepository circuitoRepository;
    private final CategoriaRepository categoriaRepository;
    private final TandaRepository tandaRepository;

    public CarreraService(CarreraRepository carreraRepository, CircuitoRepository circuitoRepository,
            CategoriaRepository categoriaRepository, TandaRepository tandaRepository) {
        this.carreraRepository = carreraRepository;
        this.circuitoRepository = circuitoRepository;
        this.categoriaRepository = categoriaRepository;
        this.tandaRepository = tandaRepository;
    }

    /** F03: la carrera nace en BORRADOR. */
    public CarreraResponse crear(CarreraRequest request) {
        Carrera carrera = new Carrera(buscarCircuito(request.circuitoId()), request.nombre(), request.fecha(),
                request.precio(), request.tiempoLimiteMin());
        return respuesta(carreraRepository.save(carrera));
    }

    /** F04: el visitante solo ve las publicadas. */
    @Transactional(readOnly = true)
    public List<CarreraResponse> listarPublicadas(LocalDate fecha) {
        List<Carrera> carreras = fecha == null
                ? carreraRepository.findByEstadoOrderByFecha(EstadoCarrera.PUBLICADA)
                : carreraRepository.findByEstadoAndFecha(EstadoCarrera.PUBLICADA, fecha);
        return carreras.stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public CarreraResponse obtener(Long id) {
        return respuesta(buscar(id));
    }

    public CarreraResponse modificar(Long id, CarreraRequest request) {
        Carrera carrera = buscarBorrador(id);
        carrera.modificar(buscarCircuito(request.circuitoId()), request.nombre(), request.fecha(), request.precio(),
                request.tiempoLimiteMin());
        return respuesta(carrera);
    }

    /** F03: BORRADOR → PUBLICADA. Con esto se abren las inscripciones (RN01). */
    public CarreraResponse publicar(Long id) {
        Carrera carrera = buscarBorrador(id);
        List<Categoria> categorias = categoriaRepository.findByCarreraIdOrderById(id);
        // Sin categorías no se puede asignar una al inscribirse (RN04).
        if (categorias.isEmpty()) {
            throw new ReglaDeNegocioException("La carrera necesita al menos una categoría para publicarse");
        }
        if (tandaRepository.countByCarreraId(id) == 0) {
            throw new ReglaDeNegocioException("La carrera necesita al menos una tanda para publicarse");
        }
        // Cada categoría necesita su hora de largada: la usa el cronometraje si falta la lectura de salida (RN15).
        List<String> sinTanda = categorias.stream().filter(c -> c.getTanda() == null).map(Categoria::getNombre).toList();
        if (!sinTanda.isEmpty()) {
            throw new ReglaDeNegocioException("Hay categorías sin tanda asignada: " + String.join(", ", sinTanda));
        }
        carrera.setEstado(EstadoCarrera.PUBLICADA);
        return respuesta(carrera);
    }

    Carrera buscar(Long id) {
        return carreraRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la carrera " + id));
    }

    /** Busca la carrera y exige que siga en BORRADOR: publicada ya tiene inscriptos y no se modifica. */
    Carrera buscarBorrador(Long id) {
        Carrera carrera = buscar(id);
        if (!carrera.esBorrador()) {
            throw new ConflictoException("La carrera " + id + " ya está publicada y no se puede modificar");
        }
        return carrera;
    }

    private Circuito buscarCircuito(Long circuitoId) {
        return circuitoRepository.findById(circuitoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el circuito " + circuitoId));
    }

    private CarreraResponse respuesta(Carrera carrera) {
        List<String> categorias = categoriaRepository.findByCarreraIdOrderById(carrera.getId()).stream()
                .map(Categoria::getNombre).toList();
        return CarreraResponse.desde(carrera, categorias);
    }
}
