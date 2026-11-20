package ar.edu.utnfc.backend.resultados.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * RN11–RN16 con el circuito de los datos iniciales (Ciudad Universitaria, cerrado, 5,366 km) y los repositorios
 * simulados en memoria: no usa base ni otros servicios.
 */
class LecturaServiceTest {

    private static final Long CICLISTA = 1L;
    private static final LocalDate HOY = LocalDate.now();
    private static final OffsetDateTime LARGADA =
            HOY.atTime(LocalTime.of(8, 0)).atZone(ZoneId.systemDefault()).toOffsetDateTime();
    // Coordenadas de los puntos de control
    private static final double[] SALIDA = {-31.428116, -64.187623};
    private static final double[] CP1 = {-31.432679, -64.179404};
    private static final double[] CP2 = {-31.424677, -64.176386};

    private final CronometrajeRepository cronometrajeRepository = mock(CronometrajeRepository.class);
    private final PuntoControlCopiaRepository puntoRepository = mock(PuntoControlCopiaRepository.class);
    private final ParticipanteRepository participanteRepository = mock(ParticipanteRepository.class);
    private final LecturaRepository lecturaRepository = mock(LecturaRepository.class);
    private final TiempoRepository tiempoRepository = mock(TiempoRepository.class);
    private final InscripcionesClient inscripcionesClient = mock(InscripcionesClient.class);
    // Radio 50 m y velocidad válida 5–60 km/h (docs/00).
    private final LecturaService servicio = new LecturaService(cronometrajeRepository, puntoRepository,
            participanteRepository, lecturaRepository, tiempoRepository, inscripcionesClient,
            mock(CarrerasClient.class), 50, 5, 60);

    private final List<Lectura> lecturas = new ArrayList<>();
    private final AtomicReference<Tiempo> tiempo = new AtomicReference<>();
    private Cronometraje cronometraje;

    @BeforeEach
    void setUp() {
        Participante participante = new Participante(1L, CICLISTA, "kc-1", 1L, 1, "Tano Martinoli", 103L, "Elite / Sub23", HOY,
                LARGADA);
        cronometraje = new Cronometraje(1L, HOY, 5.366, 900);
        when(participanteRepository.findByCiclistaIdAndFechaCarrera(CICLISTA, HOY)).thenReturn(List.of(participante));
        when(cronometrajeRepository.findById(1L)).thenReturn(Optional.of(cronometraje));
        when(puntoRepository.findByCarreraIdOrderByOrden(1L)).thenReturn(List.of(
                new PuntoControlCopia(1L, 1, TipoPunto.SALIDA, SALIDA[0], SALIDA[1]),
                new PuntoControlCopia(1L, 2, TipoPunto.CHECKPOINT, CP1[0], CP1[1]),
                new PuntoControlCopia(1L, 3, TipoPunto.CHECKPOINT, CP2[0], CP2[1]),
                new PuntoControlCopia(1L, 4, TipoPunto.LLEGADA, SALIDA[0], SALIDA[1])));
        // Repositorios en memoria
        when(lecturaRepository.findByParticipanteOrderByMomento(any())).thenAnswer(i -> new ArrayList<>(lecturas));
        when(lecturaRepository.save(any())).thenAnswer(i -> {
            lecturas.add(i.getArgument(0));
            return i.getArgument(0);
        });
        when(tiempoRepository.findByParticipante(any())).thenAnswer(i -> Optional.ofNullable(tiempo.get()));
        when(tiempoRepository.save(any())).thenAnswer(i -> {
            tiempo.set(i.getArgument(0));
            return i.getArgument(0);
        });
    }

    // ---------- RN11: carrera de la lectura ----------

    @Test
    void rn11SinInscripcionConfirmadaEseDiaDa422() {
        when(inscripcionesClient.confirmadas(9L, HOY)).thenReturn(List.of());

        assertThatThrownBy(() -> servicio.registrar(new LecturaRequest(9L, SALIDA[0], SALIDA[1], a(8, 0))))
                .isInstanceOf(ReglaDeNegocioException.class);
    }

    @Test
    void rn11ConfirmadoEnDosCarrerasDelMismoDiaDa409() {
        Participante otra = new Participante(2L, CICLISTA, "kc-1", 9L, 5, "Tano Martinoli", 203L, "Elite / Sub23", HOY, LARGADA);
        Participante esta = new Participante(1L, CICLISTA, "kc-1", 1L, 1, "Tano Martinoli", 103L, "Elite / Sub23", HOY, LARGADA);
        when(participanteRepository.findByCiclistaIdAndFechaCarrera(CICLISTA, HOY)).thenReturn(List.of(esta, otra));

        assertThatThrownBy(() -> leer(SALIDA, 8, 0)).isInstanceOf(ConflictoException.class);
    }

    @Test
    void conElCronometrajeCerradoNoSeAceptanLecturas() {
        cronometraje.cerrar();

        assertThatThrownBy(() -> leer(SALIDA, 8, 0)).isInstanceOf(ConflictoException.class);
    }

    // ---------- RN12 y RN13: punto de control ----------

    @Test
    void rn12LecturaLejosDelCircuitoDa422() {
        // ~1 km al oeste de la salida
        double[] lejos = {-31.428116, -64.198};

        assertThatThrownBy(() -> leer(lejos, 8, 0)).isInstanceOf(ReglaDeNegocioException.class);
    }

    @Test
    void rn12ALaDistanciaDelRadioSeAsociaAlPuntoMasCercano() {
        // ~30 m del checkpoint 1
        double[] cerca = {CP1[0] + 0.00027, CP1[1]};
        leer(SALIDA, 8, 0);

        assertThat(leer(cerca, 8, 4).tipo()).isEqualTo(TipoPunto.CHECKPOINT);
    }

    @Test
    void rn13EnCircuitoCerradoLaPrimeraEsSalidaYLaPosteriorALosCheckpointsEsLlegada() {
        assertThat(leer(SALIDA, 8, 0).tipo()).isEqualTo(TipoPunto.SALIDA);
        assertThat(leer(CP1, 8, 4).tipo()).isEqualTo(TipoPunto.CHECKPOINT);
        assertThat(leer(CP2, 8, 8).tipo()).isEqualTo(TipoPunto.CHECKPOINT);
        assertThat(leer(SALIDA, 8, 12).tipo()).isEqualTo(TipoPunto.LLEGADA);
    }

    // ---------- RN14: repetidas y fuera de orden ----------

    @Test
    void rn14LecturaRepetidaDelMismoPuntoSeIgnora() {
        leer(SALIDA, 8, 0);

        LecturaResponse repetida = leer(SALIDA, 8, 1);   // antes de los checkpoints: sigue siendo la salida

        assertThat(repetida.repetida()).isTrue();
        assertThat(lecturas).hasSize(1);
    }

    @Test
    void rn14LecturaFueraDeOrdenSeRegistraYMandaElTiempoARevision() {
        leer(SALIDA, 8, 0);
        leer(CP2, 8, 8);
        assertThat(leer(CP1, 8, 9).fueraDeOrden()).isTrue();   // checkpoint 1 después del 2
        leer(SALIDA, 8, 14);

        assertThat(tiempo.get().getEstado()).isEqualTo(EstadoTiempo.EN_REVISION);
        assertThat(tiempo.get().getObservaciones()).contains("fuera de orden");
    }

    // ---------- RN15 y RN16: tiempo y plausibilidad ----------

    @Test
    void rn15RecorridoCompletoConVelocidadValidaQuedaValidado() {
        leer(SALIDA, 8, 0);
        assertThat(tiempo.get().getEstado()).isEqualTo(EstadoTiempo.EN_CARRERA);
        leer(CP1, 8, 4);
        leer(CP2, 8, 8);
        leer(SALIDA, 8, 12);   // 12 minutos: 26,8 km/h

        assertThat(tiempo.get().getEstado()).isEqualTo(EstadoTiempo.VALIDADO);
        assertThat(tiempo.get().getTiempoTotalSeg()).isEqualTo(12 * 60);
        assertThat(tiempo.get().getVelocidadKmh()).isBetween(26.8, 26.9);
    }

    @Test
    void rn16SiFaltaUnCheckpointQuedaEnRevision() {
        leer(SALIDA, 8, 0);
        leer(CP1, 8, 4);
        leer(SALIDA, 8, 13);

        assertThat(tiempo.get().getEstado()).isEqualTo(EstadoTiempo.EN_REVISION);
        assertThat(tiempo.get().getObservaciones()).contains("Falta(n) 1 de 2 checkpoints");
    }

    @Test
    void rn16VelocidadImposibleQuedaEnRevision() {
        leer(SALIDA, 8, 0);
        leer(CP1, 8, 1);
        leer(CP2, 8, 2);
        leer(SALIDA, 8, 3);   // 5,366 km en 3 minutos: 107 km/h

        assertThat(tiempo.get().getEstado()).isEqualTo(EstadoTiempo.EN_REVISION);
        assertThat(tiempo.get().getObservaciones()).contains("Velocidad promedio");
    }

    // ---------- Consulta de lecturas ----------

    @Test
    void listaLasLecturasDeLaCarreraODeUnCiclista() {
        leer(SALIDA, 8, 0);
        leer(CP1, 8, 4);
        when(lecturaRepository.findByParticipanteCarreraIdAndParticipanteCiclistaIdOrderByMomento(1L, CICLISTA))
                .thenReturn(lecturas);
        when(lecturaRepository.findByParticipanteCarreraIdOrderByParticipanteDorsalAscMomentoAsc(1L))
                .thenReturn(lecturas);

        assertThat(servicio.listar(1L, CICLISTA)).extracting(LecturaResponse::tipo)
                .containsExactly(TipoPunto.SALIDA, TipoPunto.CHECKPOINT);
        assertThat(servicio.listar(1L, null)).hasSize(2);
    }

    private LecturaResponse leer(double[] punto, int hora, int minuto) {
        return servicio.registrar(new LecturaRequest(CICLISTA, punto[0], punto[1], a(hora, minuto)));
    }

    private static OffsetDateTime a(int hora, int minuto) {
        return HOY.atTime(hora, minuto).atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }
}
