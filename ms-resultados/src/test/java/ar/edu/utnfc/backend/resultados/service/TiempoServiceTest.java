package ar.edu.utnfc.backend.resultados.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.resultados.dto.CorreccionRequest;
import ar.edu.utnfc.backend.resultados.entity.Cronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoCronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import ar.edu.utnfc.backend.resultados.repository.CronometrajeRepository;
import ar.edu.utnfc.backend.resultados.repository.LecturaRepository;
import ar.edu.utnfc.backend.resultados.repository.ParticipanteRepository;
import ar.edu.utnfc.backend.resultados.repository.TiempoRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** RN17 (cierre: DNF y DNS) y F15 (revisión del administrador). */
class TiempoServiceTest {

    private final CronometrajeRepository cronometrajeRepository = mock(CronometrajeRepository.class);
    private final ParticipanteRepository participanteRepository = mock(ParticipanteRepository.class);
    private final TiempoRepository tiempoRepository = mock(TiempoRepository.class);
    private final TiempoService servicio = new TiempoService(cronometrajeRepository, participanteRepository,
            tiempoRepository, mock(LecturaRepository.class));

    private Cronometraje cronometraje;
    private Participante conLlegada;
    private Participante sinLlegada;
    private Participante sinLecturas;

    @BeforeEach
    void setUp() {
        OffsetDateTime largada = OffsetDateTime.now().minusHours(1);   // ya largó
        cronometraje = new Cronometraje(1L, LocalDate.now(), 5.366, 900);
        conLlegada = participante(1, largada);
        sinLlegada = participante(2, largada);
        sinLecturas = participante(3, largada);
        when(cronometrajeRepository.findById(1L)).thenReturn(Optional.of(cronometraje));
        when(participanteRepository.findByCarreraId(1L)).thenReturn(List.of(conLlegada, sinLlegada, sinLecturas));
    }

    @Test
    void rn17AlCerrarSinLlegadaEsDnfYSinLecturasEsDns() {
        Tiempo validado = new Tiempo(conLlegada, EstadoTiempo.EN_CARRERA);
        validado.registrarLlegada(OffsetDateTime.now().minusMinutes(20), OffsetDateTime.now().minusMinutes(8), 5.366,
                List.of(), 5, 60);
        Tiempo enCarrera = new Tiempo(sinLlegada, EstadoTiempo.EN_CARRERA);
        when(tiempoRepository.findByParticipante(conLlegada)).thenReturn(Optional.of(validado));
        when(tiempoRepository.findByParticipante(sinLlegada)).thenReturn(Optional.of(enCarrera));
        when(tiempoRepository.findByParticipante(sinLecturas)).thenReturn(Optional.empty());

        servicio.cerrar(1L);

        assertThat(cronometraje.getEstado()).isEqualTo(EstadoCronometraje.CERRADO);
        assertThat(validado.getEstado()).isEqualTo(EstadoTiempo.VALIDADO);
        assertThat(enCarrera.getEstado()).isEqualTo(EstadoTiempo.DNF);
        ArgumentCaptor<Tiempo> dns = ArgumentCaptor.forClass(Tiempo.class);
        verify(tiempoRepository).save(dns.capture());
        assertThat(dns.getValue().getEstado()).isEqualTo(EstadoTiempo.DNS);
        assertThat(dns.getValue().getParticipante()).isSameAs(sinLecturas);
    }

    @Test
    void rn17NoSeCierraAntesDeLaLargada() {
        Participante tarde = participante(4, OffsetDateTime.now().plusHours(2));
        when(participanteRepository.findByCarreraId(1L)).thenReturn(List.of(tarde));

        assertThatThrownBy(() -> servicio.cerrar(1L)).isInstanceOf(ConflictoException.class);
        assertThat(cronometraje.getEstado()).isEqualTo(EstadoCronometraje.ABIERTO);
    }

    @Test
    void f15ElAdministradorCorrigeUnTiempoEnRevisionYQuedaValidado() {
        Tiempo enRevision = enRevision();
        cronometraje.cerrar();
        OffsetDateTime salida = enRevision.getSalida();

        servicio.corregir(10L, new CorreccionRequest(null, salida.plusMinutes(15), "Falló la antena del checkpoint"));

        assertThat(enRevision.getEstado()).isEqualTo(EstadoTiempo.VALIDADO);
        assertThat(enRevision.getTiempoTotalSeg()).isEqualTo(15 * 60);
        assertThat(enRevision.getRevision()).startsWith("Corregido");
    }

    @Test
    void f15DescartarDejaAlCiclistaComoDescartado() {
        Tiempo enRevision = enRevision();
        cronometraje.cerrar();

        servicio.descartar(10L, "Cortó camino");

        assertThat(enRevision.getEstado()).isEqualTo(EstadoTiempo.DESCARTADO);
    }

    @Test
    void f15NoSeRevisaConElCronometrajeAbiertoNiUnTiempoQueNoEstaEnRevision() {
        enRevision();
        assertThatThrownBy(() -> servicio.validar(10L, "ok")).isInstanceOf(ConflictoException.class);

        cronometraje.cerrar();
        servicio.validar(10L, "ok");
        assertThatThrownBy(() -> servicio.validar(10L, "otra vez")).isInstanceOf(ConflictoException.class);
    }

    private Tiempo enRevision() {
        Tiempo tiempo = new Tiempo(conLlegada, EstadoTiempo.EN_CARRERA);
        OffsetDateTime salida = OffsetDateTime.now().minusMinutes(30);
        tiempo.registrarLlegada(salida, salida.plusMinutes(13), 5.366, List.of("Falta(n) 1 de 2 checkpoints"), 5, 60);
        when(tiempoRepository.findById(10L)).thenReturn(Optional.of(tiempo));
        when(tiempoRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        return tiempo;
    }

    private static Participante participante(int dorsal, OffsetDateTime largada) {
        return new Participante(1L, (long) dorsal, "kc-" + dorsal, (long) dorsal, dorsal, "Ciclista " + dorsal, 103L, "Elite / Sub23",
                largada.toLocalDate(), largada);
    }
}
