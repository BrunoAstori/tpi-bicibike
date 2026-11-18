package ar.edu.utnfc.backend.inscripciones.service;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import ar.edu.utnfc.backend.inscripciones.cliente.CarrerasClient;
import ar.edu.utnfc.backend.inscripciones.dto.InscripcionResponse;
import ar.edu.utnfc.backend.inscripciones.dto.ParticipanteResponse;
import ar.edu.utnfc.backend.inscripciones.entity.Ciclista;
import ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion;
import ar.edu.utnfc.backend.inscripciones.entity.Inscripcion;
import ar.edu.utnfc.backend.inscripciones.repository.CiclistaRepository;
import ar.edu.utnfc.backend.inscripciones.repository.InscripcionRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.MonthDay;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class InscripcionService {

    private static final Logger log = LoggerFactory.getLogger(InscripcionService.class);

    private final InscripcionRepository inscripcionRepository;
    private final CiclistaRepository ciclistaRepository;
    private final CarrerasClient carrerasClient;
    private final int cierreHoras;
    private final int vencimientoPagoHoras;
    private final int reembolsoAnticipacionHoras;
    private final MonthDay corteEdad;

    public InscripcionService(InscripcionRepository inscripcionRepository, CiclistaRepository ciclistaRepository,
            CarrerasClient carrerasClient,
            @Value("${inscripciones.cierre-horas}") int cierreHoras,
            @Value("${inscripciones.vencimiento-pago-horas}") int vencimientoPagoHoras,
            @Value("${inscripciones.reembolso-anticipacion-horas}") int reembolsoAnticipacionHoras,
            @Value("${inscripciones.edad-corte}") String corteEdad) {
        this.inscripcionRepository = inscripcionRepository;
        this.ciclistaRepository = ciclistaRepository;
        this.carrerasClient = carrerasClient;
        this.cierreHoras = cierreHoras;
        this.vencimientoPagoHoras = vencimientoPagoHoras;
        this.reembolsoAnticipacionHoras = reembolsoAnticipacionHoras;
        this.corteEdad = MonthDay.parse("--" + corteEdad);   // "MM-DD" de application.yml
    }

    /** F05: valida, asigna categoría y dorsal y registra la inscripción PENDIENTE_PAGO. */
    public InscripcionResponse inscribir(String keycloakId, Long carreraId) {
        // RN02: perfil completo (fecha de nacimiento y género)
        Ciclista ciclista = ciclistaRepository.findByKeycloakId(keycloakId).filter(Ciclista::perfilCompleto)
                .orElseThrow(() -> new ReglaDeNegocioException(
                        "Perfil incompleto: cargue fecha de nacimiento y género en /api/ciclistas antes de inscribirse"));

        // RN03: una sola inscripción activa (PENDIENTE_PAGO o CONFIRMADA) por ciclista y carrera
        if (inscripcionRepository.existsByCarreraIdAndCiclistaIdAndEstadoIn(carreraId, ciclista.getId(),
                EstadoInscripcion.ACTIVOS)) {
            throw new ConflictoException("Ya tiene una inscripción activa en la carrera " + carreraId);
        }

        // Datos de ms-carreras: si no responde, 503 y no se guarda nada.
        CarrerasClient.Carrera carrera = carrerasClient.carrera(carreraId);

        // RN01: solo carreras publicadas
        if (!carrera.publicada()) {
            throw new ConflictoException("La carrera " + carreraId + " no está publicada");
        }

        // RN04: categoría por género y edad cumplida a la fecha de corte (configurable, 31/12) del año de la carrera
        LocalDate fechaCorte = corteEdad.atYear(carrera.fecha().getYear());
        int edad = ciclista.edadAl(fechaCorte);
        CarrerasClient.Categoria categoria = carrerasClient.categorias(carreraId).stream()
                .filter(c -> c.corresponde(ciclista.getGenero(), edad))
                .findFirst()
                .orElseThrow(() -> new ReglaDeNegocioException("La carrera no tiene categoría para género "
                        + ciclista.getGenero() + " y " + edad + " años al " + fechaCorte));

        // RN01: las inscripciones cierran 24 h (configurable) antes de la largada
        OffsetDateTime largada = largada(carrera, categoria);
        OffsetDateTime cierre = largada.minusHours(cierreHoras);
        OffsetDateTime ahora = OffsetDateTime.now();
        if (!ahora.isBefore(cierre)) {
            throw new ConflictoException("Las inscripciones cierran " + cierreHoras + " h antes de la largada");
        }

        // RN05: dorsal único por carrera, el siguiente libre del rango de la categoría
        int dorsal = siguienteDorsalLibre(carreraId, categoria);

        // RN06: vence a las 48 h (configurable) sin pago, o al cierre de inscripciones si llega antes
        OffsetDateTime plazoPago = ahora.plusHours(vencimientoPagoHoras);
        OffsetDateTime venceEn = plazoPago.isBefore(cierre) ? plazoPago : cierre;

        Inscripcion inscripcion = new Inscripcion(ciclista, carreraId, categoria.id(), categoria.nombre(),
                carrera.fecha(), largada, carrera.precio(), dorsal, ahora, venceEn);
        // F06 (etapa 5): acá se pedirá el cobro a ms-pagos.
        try {
            // RN03 y RN05 ante inscripciones simultáneas: las dos pasan los controles de arriba, pero los índices
            // únicos de data.sql rechazan la segunda. saveAndFlush hace el INSERT ya, para poder responder 409.
            return InscripcionResponse.desde(inscripcionRepository.saveAndFlush(inscripcion));
        } catch (DataIntegrityViolationException e) {
            throw new ConflictoException("Otra inscripción simultánea tomó el mismo lugar (ciclista o dorsal en la "
                    + "carrera " + carreraId + "). Consulte sus inscripciones o reintente");
        }
    }

    /** F18: inscripciones del ciclista del token. */
    @Transactional(readOnly = true)
    public List<InscripcionResponse> listarPropias(String keycloakId) {
        return inscripcionRepository.findByCiclistaKeycloakIdOrderByFechaInscripcionDesc(keycloakId).stream()
                .map(InscripcionResponse::desde).toList();
    }

    /** RN20: el organizador y el administrador ven cualquiera; el ciclista, solo las propias. */
    @Transactional(readOnly = true)
    public InscripcionResponse obtener(Long id, String keycloakId, boolean puedeVerTodas) {
        return InscripcionResponse.desde(buscarVisible(id, keycloakId, puedeVerTodas));
    }

    @Transactional(readOnly = true)
    public List<InscripcionResponse> listarPorCarrera(Long carreraId, EstadoInscripcion estado) {
        List<Inscripcion> inscripciones = estado == null
                ? inscripcionRepository.findByCarreraIdOrderByDorsal(carreraId)
                : inscripcionRepository.findByCarreraIdAndEstadoOrderByDorsal(carreraId, estado);
        return inscripciones.stream().map(InscripcionResponse::desde).toList();
    }

    /** Padrón para ms-resultados: inscriptos CONFIRMADOS de la carrera, por dorsal. */
    @Transactional(readOnly = true)
    public List<ParticipanteResponse> padron(Long carreraId) {
        return inscripcionRepository.findByCarreraIdAndEstadoOrderByDorsal(carreraId, EstadoInscripcion.CONFIRMADA)
                .stream().map(ParticipanteResponse::desde).toList();
    }

    /** RN11 (ms-resultados): inscripciones CONFIRMADAS del ciclista en carreras de esa fecha (0, 1 o más). */
    @Transactional(readOnly = true)
    public List<ParticipanteResponse> confirmadas(Long ciclistaId, LocalDate fecha) {
        return inscripcionRepository.findByCiclistaIdAndFechaCarreraAndEstado(ciclistaId, fecha,
                EstadoInscripcion.CONFIRMADA).stream().map(ParticipanteResponse::desde).toList();
    }

    /** F09: el ciclista cancela una inscripción propia. */
    public InscripcionResponse cancelar(Long id, String keycloakId) {
        Inscripcion inscripcion = buscarVisible(id, keycloakId, false);
        OffsetDateTime ahora = OffsetDateTime.now();
        // RN09: se puede cancelar siempre antes de la largada
        if (!ahora.isBefore(inscripcion.getLargada())) {
            throw new ConflictoException("La carrera ya largó: la inscripción no se puede cancelar");
        }
        // RN09: reembolso total si faltan 72 h (configurable) o más; si estaba pagada lo sabe el estado
        boolean conAnticipacion = !ahora.plusHours(reembolsoAnticipacionHoras).isAfter(inscripcion.getLargada());
        inscripcion.cancelar(conAnticipacion, ahora);
        // F10 (etapa 5, opcional): si conReembolso, pedir el reembolso a ms-pagos.
        return InscripcionResponse.desde(inscripcion);
    }

    /** F07: ms-pagos avisa que el pago se aprobó. RN08: idempotente; VENCIDA o CANCELADA → 409, no se reactiva. */
    public InscripcionResponse confirmar(Long id) {
        Inscripcion inscripcion = buscar(id);
        inscripcion.confirmar();
        return InscripcionResponse.desde(inscripcion);
    }

    /** F08, RN06: vence las impagas cuyo plazo pasó. Su dorsal queda libre porque ya no está en un estado activo. */
    @Scheduled(fixedDelayString = "${inscripciones.vencimiento-frecuencia}")
    public void vencerImpagas() {
        List<Inscripcion> impagas = inscripcionRepository.findByEstadoAndVenceEnBefore(
                EstadoInscripcion.PENDIENTE_PAGO, OffsetDateTime.now());
        impagas.forEach(Inscripcion::vencer);
        if (!impagas.isEmpty()) {
            log.info("Vencidas por falta de pago: {}", impagas.stream().map(Inscripcion::getId).toList());
        }
    }

    /** Fecha de la carrera + hora de largada de la tanda de la categoría, en la zona horaria del servicio (Córdoba). */
    private OffsetDateTime largada(CarrerasClient.Carrera carrera, CarrerasClient.Categoria categoria) {
        CarrerasClient.Tanda tanda = carrerasClient.tandas(carrera.id()).stream()
                .filter(t -> t.id().equals(categoria.tandaId()))
                .findFirst()
                .orElseThrow(() -> new ReglaDeNegocioException(
                        "La categoría " + categoria.nombre() + " no tiene tanda de largada"));
        return LocalDateTime.of(carrera.fecha(), tanda.horaLargada()).atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private int siguienteDorsalLibre(Long carreraId, CarrerasClient.Categoria categoria) {
        Set<Integer> ocupados = new HashSet<>(inscripcionRepository.findDorsales(carreraId, EstadoInscripcion.ACTIVOS));
        for (int dorsal = categoria.dorsalDesde(); dorsal <= categoria.dorsalHasta(); dorsal++) {
            if (!ocupados.contains(dorsal)) {
                return dorsal;
            }
        }
        throw new ConflictoException("No quedan dorsales libres en la categoría " + categoria.nombre());
    }

    private Inscripcion buscar(Long id) {
        return inscripcionRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la inscripción " + id));
    }

    private Inscripcion buscarVisible(Long id, String keycloakId, boolean puedeVerTodas) {
        Inscripcion inscripcion = buscar(id);
        // RN20: el ciclista solo ve y modifica lo propio (sub del token = dueño)
        if (!puedeVerTodas && !inscripcion.esDe(keycloakId)) {
            throw new AccessDeniedException("La inscripción " + id + " es de otro ciclista");
        }
        return inscripcion;
    }
}
