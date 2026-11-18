package ar.edu.utnfc.backend.resultados.service;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.resultados.dto.CorreccionRequest;
import ar.edu.utnfc.backend.resultados.dto.LecturaResponse;
import ar.edu.utnfc.backend.resultados.dto.TiempoResponse;
import ar.edu.utnfc.backend.resultados.entity.Cronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoCronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import ar.edu.utnfc.backend.resultados.repository.CronometrajeRepository;
import ar.edu.utnfc.backend.resultados.repository.LecturaRepository;
import ar.edu.utnfc.backend.resultados.repository.ParticipanteRepository;
import ar.edu.utnfc.backend.resultados.repository.TiempoRepository;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** F13 cierre del cronometraje y F15 revisión de tiempos por el administrador. */
@Service
@Transactional
public class TiempoService {

    private static final Logger log = LoggerFactory.getLogger(TiempoService.class);

    private final CronometrajeRepository cronometrajeRepository;
    private final ParticipanteRepository participanteRepository;
    private final TiempoRepository tiempoRepository;
    private final LecturaRepository lecturaRepository;

    public TiempoService(CronometrajeRepository cronometrajeRepository, ParticipanteRepository participanteRepository,
            TiempoRepository tiempoRepository, LecturaRepository lecturaRepository) {
        this.cronometrajeRepository = cronometrajeRepository;
        this.participanteRepository = participanteRepository;
        this.tiempoRepository = tiempoRepository;
        this.lecturaRepository = lecturaRepository;
    }

    /** F13: cierre manual del organizador. RN17: 409 si todavía no largó. */
    public List<TiempoResponse> cerrar(Long carreraId) {
        Cronometraje cronometraje = buscarCronometraje(carreraId);
        OffsetDateTime largada = primeraLargada(carreraId)
                .orElseThrow(() -> new ConflictoException("La carrera " + carreraId + " no tiene participantes"));
        if (OffsetDateTime.now().isBefore(largada)) {
            throw new ConflictoException("No se puede cerrar el cronometraje antes de la largada (" + largada + ")");
        }
        cerrar(cronometraje);
        return listar(carreraId, null);
    }

    /** F13, RN17: cada minuto (configurable) cierra los cronometrajes que pasaron el tiempo límite. */
    @Scheduled(fixedDelayString = "${resultados.cierre-frecuencia}")
    public void cerrarVencidos() {
        for (Cronometraje c : cronometrajeRepository.findByEstado(EstadoCronometraje.ABIERTO)) {
            Optional<OffsetDateTime> largada = primeraLargada(c.getCarreraId());
            if (largada.isPresent() && OffsetDateTime.now().isAfter(largada.get().plusMinutes(c.getTiempoLimiteMin()))) {
                cerrar(c);
                log.info("Cronometraje de la carrera {} cerrado por tiempo límite", c.getCarreraId());
            }
        }
    }

    /** RN17: con salida (o alguna lectura) y sin llegada: DNF. Sin ninguna lectura: DNS. */
    private void cerrar(Cronometraje cronometraje) {
        cronometraje.cerrar();
        for (Participante p : participanteRepository.findByCarreraId(cronometraje.getCarreraId())) {
            Optional<Tiempo> tiempo = tiempoRepository.findByParticipante(p);
            if (tiempo.isEmpty()) {
                tiempoRepository.save(new Tiempo(p, EstadoTiempo.DNS));
            } else if (tiempo.get().getEstado() == EstadoTiempo.EN_CARRERA) {
                tiempo.get().marcarDnf();
            }
        }
    }

    @Transactional(readOnly = true)
    public List<TiempoResponse> listar(Long carreraId, EstadoTiempo estado) {
        buscarCronometraje(carreraId);
        List<Tiempo> tiempos = estado == null
                ? tiempoRepository.findByParticipanteCarreraIdOrderByParticipanteDorsal(carreraId)
                : tiempoRepository.findByParticipanteCarreraIdAndEstadoOrderByParticipanteDorsal(carreraId, estado);
        return tiempos.stream().map(this::respuesta).toList();
    }

    @Transactional(readOnly = true)
    public TiempoResponse obtener(Long id) {
        return respuesta(buscarTiempo(id));
    }

    // F15 (D14): el administrador resuelve los tiempos EN_REVISION, con el cronometraje ya cerrado.

    public TiempoResponse validar(Long id, String motivo) {
        Tiempo tiempo = buscarParaRevisar(id);
        tiempo.validar(motivo);
        return respuesta(tiempo);
    }

    public TiempoResponse corregir(Long id, CorreccionRequest correccion) {
        Tiempo tiempo = buscarParaRevisar(id);
        Cronometraje cronometraje = buscarCronometraje(tiempo.getParticipante().getCarreraId());
        tiempo.corregir(correccion.salida(), correccion.llegada(), cronometraje.getDistanciaKm(), correccion.motivo());
        return respuesta(tiempo);
    }

    public TiempoResponse descartar(Long id, String motivo) {
        Tiempo tiempo = buscarParaRevisar(id);
        tiempo.descartar(motivo);
        return respuesta(tiempo);
    }

    /** Se revisa después del cierre: así ninguna lectura tardía puede pisar la decisión del administrador. */
    private Tiempo buscarParaRevisar(Long id) {
        Tiempo tiempo = buscarTiempo(id);
        buscarCronometraje(tiempo.getParticipante().getCarreraId()).verificarCerrado();
        return tiempo;
    }

    private Optional<OffsetDateTime> primeraLargada(Long carreraId) {
        return participanteRepository.findByCarreraId(carreraId).stream().map(Participante::getLargada)
                .min(OffsetDateTime::compareTo);
    }

    private Cronometraje buscarCronometraje(Long carreraId) {
        return cronometrajeRepository.findById(carreraId).orElseThrow(() -> new RecursoNoEncontradoException(
                "La carrera " + carreraId + " no tiene cronometraje abierto (todavía no llegó ninguna lectura)"));
    }

    private Tiempo buscarTiempo(Long id) {
        return tiempoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe el tiempo " + id));
    }

    private TiempoResponse respuesta(Tiempo tiempo) {
        List<LecturaResponse> lecturas = lecturaRepository.findByParticipanteOrderByMomento(tiempo.getParticipante())
                .stream().map(l -> LecturaResponse.desde(l, false)).toList();
        return TiempoResponse.desde(tiempo, lecturas);
    }
}
