package ar.edu.utnfc.backend.resultados.service;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import ar.edu.utnfc.backend.resultados.cliente.CarrerasClient;
import ar.edu.utnfc.backend.resultados.cliente.InscripcionesClient;
import ar.edu.utnfc.backend.resultados.dto.LecturaRequest;
import ar.edu.utnfc.backend.resultados.dto.LecturaResponse;
import ar.edu.utnfc.backend.resultados.entity.Cronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Lectura;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.PuntoControlCopia;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import ar.edu.utnfc.backend.resultados.entity.TipoPunto;
import ar.edu.utnfc.backend.resultados.repository.CronometrajeRepository;
import ar.edu.utnfc.backend.resultados.repository.LecturaRepository;
import ar.edu.utnfc.backend.resultados.repository.ParticipanteRepository;
import ar.edu.utnfc.backend.resultados.repository.PuntoControlCopiaRepository;
import ar.edu.utnfc.backend.resultados.repository.TiempoRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F11 y F12: recibe las lecturas del chip, las asocia a un punto de control y calcula el tiempo. */
@Service
@Transactional
public class LecturaService {

    private final CronometrajeRepository cronometrajeRepository;
    private final PuntoControlCopiaRepository puntoRepository;
    private final ParticipanteRepository participanteRepository;
    private final LecturaRepository lecturaRepository;
    private final TiempoRepository tiempoRepository;
    private final InscripcionesClient inscripcionesClient;
    private final CarrerasClient carrerasClient;
    private final double radioMetros;
    private final double velocidadMinima;
    private final double velocidadMaxima;

    public LecturaService(CronometrajeRepository cronometrajeRepository, PuntoControlCopiaRepository puntoRepository,
            ParticipanteRepository participanteRepository, LecturaRepository lecturaRepository,
            TiempoRepository tiempoRepository, InscripcionesClient inscripcionesClient, CarrerasClient carrerasClient,
            @Value("${resultados.radio-metros}") double radioMetros,
            @Value("${resultados.velocidad-minima-kmh}") double velocidadMinima,
            @Value("${resultados.velocidad-maxima-kmh}") double velocidadMaxima) {
        this.cronometrajeRepository = cronometrajeRepository;
        this.puntoRepository = puntoRepository;
        this.participanteRepository = participanteRepository;
        this.lecturaRepository = lecturaRepository;
        this.tiempoRepository = tiempoRepository;
        this.inscripcionesClient = inscripcionesClient;
        this.carrerasClient = carrerasClient;
        this.radioMetros = radioMetros;
        this.velocidadMinima = velocidadMinima;
        this.velocidadMaxima = velocidadMaxima;
    }

    /** F11: registra una lectura. Devuelve repetida = true si se ignoró (RN14). */
    public LecturaResponse registrar(LecturaRequest request) {
        // RN11: la carrera sale de la inscripción confirmada del ciclista en una carrera de ese día
        LocalDate fecha = request.hora().atZoneSameInstant(ZoneId.systemDefault()).toLocalDate();
        Participante participante = participanteDelDia(request.idCiclista(), fecha);
        Cronometraje cronometraje = cronometrajeRepository.findById(participante.getCarreraId()).orElseThrow();
        cronometraje.verificarAbierto();   // cerrado o publicado: 409, ya no se aceptan lecturas

        List<PuntoControlCopia> puntos = puntoRepository.findByCarreraIdOrderByOrden(participante.getCarreraId());
        List<Lectura> previas = lecturaRepository.findByParticipanteOrderByMomento(participante);

        // RN12: el punto de control más cercano dentro del radio (50 m, configurable)
        PuntoControlCopia punto = puntos.stream()
                .filter(p -> p.distanciaMetros(request.latitud(), request.longitud()) <= radioMetros)
                .min(Comparator.comparingDouble(p -> p.distanciaMetros(request.latitud(), request.longitud())))
                .orElseThrow(() -> new ReglaDeNegocioException("Lectura fuera del circuito: no hay un punto de control"
                        + " a menos de " + radioMetros + " m"));

        // RN13: circuito cerrado (salida y llegada en el mismo lugar). La primera lectura ahí es la salida; una
        // posterior, después de pasar por algún checkpoint, es la llegada. Antes de eso es la salida repetida (RN14).
        PuntoControlCopia llegada = puntos.getLast();
        if (punto.getTipo() == TipoPunto.SALIDA && punto.mismoLugarQue(llegada)
                && leyo(previas, TipoPunto.SALIDA) && leyo(previas, TipoPunto.CHECKPOINT)) {
            punto = llegada;
        }

        // RN14: una lectura repetida del mismo punto se ignora (idempotente)
        int orden = punto.getOrden();
        Optional<Lectura> repetida = previas.stream().filter(l -> l.getPuntoOrden() == orden).findFirst();
        if (repetida.isPresent()) {
            return LecturaResponse.desde(repetida.get(), true);
        }

        // RN14: fuera de orden si el orden de los puntos no coincide con el de las horas (ej.: checkpoint 2 antes que
        // el 1). Se registra igual y el tiempo va a revisión.
        boolean fueraDeOrden = previas.stream()
                .anyMatch(l -> (l.getPuntoOrden() > orden) != l.getMomento().isAfter(request.hora()));
        Lectura lectura = lecturaRepository.save(new Lectura(participante, punto, request.latitud(),
                request.longitud(), request.hora(), OffsetDateTime.now(), fueraDeOrden));

        // Primera lectura: el ciclista queda EN_CARRERA. Si ya hay llegada, se (re)calcula el tiempo.
        Tiempo tiempo = tiempoRepository.findByParticipante(participante)
                .orElseGet(() -> tiempoRepository.save(new Tiempo(participante, EstadoTiempo.EN_CARRERA)));
        List<Lectura> todas = new ArrayList<>(previas);
        todas.add(lectura);
        calcularTiempo(tiempo, participante, cronometraje, puntos, todas);
        return LecturaResponse.desde(lectura, false);
    }

    /** Lecturas registradas de una carrera (por dorsal y hora) o, si viene ciclistaId, solo las de ese ciclista. */
    @Transactional(readOnly = true)
    public List<LecturaResponse> listar(Long carreraId, Long ciclistaId) {
        List<Lectura> lecturas = ciclistaId == null
                ? lecturaRepository.findByParticipanteCarreraIdOrderByParticipanteDorsalAscMomentoAsc(carreraId)
                : lecturaRepository.findByParticipanteCarreraIdAndParticipanteCiclistaIdOrderByMomento(carreraId,
                        ciclistaId);
        return lecturas.stream().map(l -> LecturaResponse.desde(l, false)).toList();
    }

    /** RN15 y RN16: tiempo total y plausibilidad. Sin lectura de llegada el ciclista sigue EN_CARRERA. */
    private void calcularTiempo(Tiempo tiempo, Participante participante, Cronometraje cronometraje,
            List<PuntoControlCopia> puntos, List<Lectura> lecturas) {
        Optional<Lectura> llegada = buscar(lecturas, TipoPunto.LLEGADA);
        if (llegada.isEmpty()) {
            return;
        }
        List<String> inconsistencias = new ArrayList<>();
        // RN15: si falta la salida se usa la hora oficial de la tanda, y el tiempo va a revisión
        OffsetDateTime salida = buscar(lecturas, TipoPunto.SALIDA).map(Lectura::getMomento).orElse(null);
        if (salida == null) {
            salida = participante.getLargada();
            inconsistencias.add("Sin lectura de salida: se usó la hora oficial de la tanda");
        }
        // RN16: falta algún checkpoint
        long checkpoints = puntos.stream().filter(p -> p.getTipo() == TipoPunto.CHECKPOINT).count();
        long leidos = lecturas.stream().filter(l -> l.getTipo() == TipoPunto.CHECKPOINT).count();
        if (leidos < checkpoints) {
            inconsistencias.add("Falta(n) " + (checkpoints - leidos) + " de " + checkpoints + " checkpoints");
        }
        // RN14: alguna lectura fuera de orden
        if (lecturas.stream().anyMatch(Lectura::isFueraDeOrden)) {
            inconsistencias.add("Hay lecturas fuera de orden");
        }
        // RN15 y RN16: la entidad calcula tiempo y velocidad y decide VALIDADO o EN_REVISION
        tiempo.registrarLlegada(salida, llegada.get().getMomento(), cronometraje.getDistanciaKm(), inconsistencias,
                velocidadMinima, velocidadMaxima);
    }

    /** RN11: primero en los padrones copiados; si no está, se pregunta a ms-inscripciones y se abre el cronometraje. */
    private Participante participanteDelDia(Long ciclistaId, LocalDate fecha) {
        List<Participante> candidatos = participanteRepository.findByCiclistaIdAndFechaCarrera(ciclistaId, fecha);
        if (candidatos.isEmpty()) {
            List<InscripcionesClient.Inscripto> confirmadas = inscripcionesClient.confirmadas(ciclistaId, fecha);
            if (confirmadas.isEmpty()) {
                throw new ReglaDeNegocioException("El ciclista " + ciclistaId + " no tiene una inscripción confirmada"
                        + " en una carrera del " + fecha);
            }
            confirmadas.stream().map(InscripcionesClient.Inscripto::carreraId).distinct()
                    .forEach(this::abrirCronometraje);
            candidatos = participanteRepository.findByCiclistaIdAndFechaCarrera(ciclistaId, fecha);
        }
        if (candidatos.size() > 1) {
            throw new ConflictoException("El ciclista " + ciclistaId + " está confirmado en más de una carrera del "
                    + fecha + ": no se puede saber a cuál corresponde la lectura");
        }
        if (candidatos.isEmpty()) {
            throw new ReglaDeNegocioException("El ciclista " + ciclistaId + " no está en el padrón de la carrera");
        }
        return candidatos.getFirst();
    }

    /**
     * Abre el cronometraje: copia fecha, distancia, tiempo límite y puntos de control (ms-carreras) y el padrón de
     * confirmados (ms-inscripciones). Si ya estaba abierto solo agrega a los confirmados que falten.
     * Desde acá, el día de la carrera ms-resultados no depende de los otros servicios para esos ciclistas.
     */
    private void abrirCronometraje(Long carreraId) {
        if (!cronometrajeRepository.existsById(carreraId)) {
            CarrerasClient.Carrera carrera = carrerasClient.carrera(carreraId);
            CarrerasClient.Circuito circuito = carrerasClient.circuito(carrera.circuitoId());
            circuito.puntos().forEach(p -> puntoRepository.save(new PuntoControlCopia(carreraId, p.orden(),
                    TipoPunto.valueOf(p.tipo()), p.latitud(), p.longitud())));
            cronometrajeRepository.save(new Cronometraje(carreraId, carrera.fecha(), circuito.distanciaKm(),
                    carrera.tiempoLimiteMin()));
        }
        for (InscripcionesClient.Inscripto i : inscripcionesClient.padron(carreraId)) {
            if (!participanteRepository.existsByCarreraIdAndCiclistaId(carreraId, i.ciclistaId())) {
                participanteRepository.save(new Participante(carreraId, i.ciclistaId(), i.keycloakId(), i.inscripcionId(),
                        i.dorsal(), i.nombre(), i.categoriaId(), i.categoriaNombre(), i.fechaCarrera(), i.largada()));
            }
        }
    }

    private static boolean leyo(List<Lectura> lecturas, TipoPunto tipo) {
        return buscar(lecturas, tipo).isPresent();
    }

    private static Optional<Lectura> buscar(List<Lectura> lecturas, TipoPunto tipo) {
        return lecturas.stream().filter(l -> l.getTipo() == tipo).findFirst();
    }
}
