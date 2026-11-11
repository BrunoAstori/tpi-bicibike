package ar.edu.utnfc.backend.carreras.service;

import ar.edu.utnfc.backend.carreras.cliente.OsrmClient;
import ar.edu.utnfc.backend.carreras.cliente.RutaOsrm;
import ar.edu.utnfc.backend.carreras.dto.CircuitoRequest;
import ar.edu.utnfc.backend.carreras.dto.CircuitoResponse;
import ar.edu.utnfc.backend.carreras.dto.PuntoRequest;
import ar.edu.utnfc.backend.carreras.entity.Circuito;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import ar.edu.utnfc.backend.carreras.entity.TipoPunto;
import ar.edu.utnfc.backend.carreras.repository.CarreraRepository;
import ar.edu.utnfc.backend.carreras.repository.CircuitoRepository;
import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CircuitoService {

    private final CircuitoRepository circuitoRepository;
    private final CarreraRepository carreraRepository;
    private final OsrmClient osrmClient;

    public CircuitoService(CircuitoRepository circuitoRepository, CarreraRepository carreraRepository,
            OsrmClient osrmClient) {
        this.circuitoRepository = circuitoRepository;
        this.carreraRepository = carreraRepository;
        this.osrmClient = osrmClient;
    }

    public CircuitoResponse crear(CircuitoRequest request) {
        validarPuntos(request.puntos());
        // RN10: si OSRM falla, lanza ServicioExternoException (502) antes de guardar nada.
        RutaOsrm ruta = trazar(request.puntos());
        Circuito circuito = new Circuito(request.nombre());
        aplicarTrazado(circuito, request.puntos(), ruta);
        return CircuitoResponse.desde(circuitoRepository.save(circuito));
    }

    @Transactional(readOnly = true)
    public List<CircuitoResponse> listar() {
        return circuitoRepository.findAll().stream().map(CircuitoResponse::desde).toList();
    }

    @Transactional(readOnly = true)
    public CircuitoResponse obtener(Long id) {
        return CircuitoResponse.desde(buscar(id));
    }

    public CircuitoResponse modificar(Long id, CircuitoRequest request) {
        Circuito circuito = buscar(id);
        // Una carrera publicada ya tiene inscriptos sobre este recorrido: no se cambia.
        if (carreraRepository.existsByCircuitoIdAndEstado(id, EstadoCarrera.PUBLICADA)) {
            throw new ConflictoException("El circuito tiene carreras publicadas y no se puede modificar");
        }
        validarPuntos(request.puntos());
        RutaOsrm ruta = trazar(request.puntos());

        circuito.setNombre(request.nombre());
        circuito.getPuntos().clear();
        // Hibernate inserta antes de borrar: sin este flush, los puntos nuevos chocarían con
        // la restricción única (circuito_id, orden) de los viejos.
        circuitoRepository.flush();
        aplicarTrazado(circuito, request.puntos(), ruta);
        return CircuitoResponse.desde(circuito);
    }

    private Circuito buscar(Long id) {
        return circuitoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el circuito " + id));
    }

    // RN10: se exigen salida y llegada; los checkpoints son opcionales.
    private void validarPuntos(List<PuntoRequest> puntos) {
        if (puntos.size() < 2) {
            throw new ReglaDeNegocioException("El circuito necesita al menos dos puntos: la salida y la llegada");
        }
    }

    private RutaOsrm trazar(List<PuntoRequest> puntos) {
        RutaOsrm ruta = osrmClient.trazar(puntos);
        // Sin distancia no se puede validar la velocidad (RN16): pasa si salida y llegada coinciden sin checkpoints.
        if (ruta.distanciaMetros() <= 0) {
            throw new ReglaDeNegocioException("El recorrido trazado tiene distancia 0: agregue checkpoints");
        }
        return ruta;
    }

    /** El orden de la lista define el tipo: primero la salida, último la llegada, en el medio los checkpoints. */
    private void aplicarTrazado(Circuito circuito, List<PuntoRequest> puntos, RutaOsrm ruta) {
        for (int i = 0; i < puntos.size(); i++) {
            TipoPunto tipo = i == 0 ? TipoPunto.SALIDA
                    : i == puntos.size() - 1 ? TipoPunto.LLEGADA
                    : TipoPunto.CHECKPOINT;
            circuito.agregarPunto(tipo, i + 1, puntos.get(i).latitud(), puntos.get(i).longitud());
        }
        circuito.setDistanciaKm(Math.round(ruta.distanciaMetros()) / 1000.0);
        circuito.setTrazado(ruta.trazado());
        circuito.setFechaTrazado(OffsetDateTime.now());
    }
}
