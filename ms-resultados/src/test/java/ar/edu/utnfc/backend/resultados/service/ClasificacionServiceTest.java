package ar.edu.utnfc.backend.resultados.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.resultados.dto.ClasificacionCategoria;
import ar.edu.utnfc.backend.resultados.dto.FilaClasificacion;
import ar.edu.utnfc.backend.resultados.dto.ResultadoPropioResponse;
import ar.edu.utnfc.backend.resultados.entity.Cronometraje;
import ar.edu.utnfc.backend.resultados.entity.EstadoTiempo;
import ar.edu.utnfc.backend.resultados.entity.Participante;
import ar.edu.utnfc.backend.resultados.entity.ResultadoPublicado;
import ar.edu.utnfc.backend.resultados.entity.Tiempo;
import ar.edu.utnfc.backend.resultados.repository.CronometrajeRepository;
import ar.edu.utnfc.backend.resultados.repository.ResultadoPublicadoRepository;
import ar.edu.utnfc.backend.resultados.repository.TiempoRepository;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** RN18 (orden, empates, diferencias, DNF al final, sin DNS) y RN19 (publicación). */
class ClasificacionServiceTest {

    private static final OffsetDateTime LARGADA = OffsetDateTime.parse("2026-11-20T08:00:00-03:00");

    @Test
    void rn18OrdenaPorTiempoConEmpatesDiferenciasYDnfAlFinal() {
        List<Tiempo> tiempos = List.of(
                validado(1, 103L, 15 * 60),
                validado(2, 103L, 12 * 60),
                validado(3, 103L, 15 * 60),     // empata con el dorsal 1
                validado(4, 103L, 16 * 60),
                conEstado(5, 103L, EstadoTiempo.DNF),
                conEstado(6, 103L, EstadoTiempo.DESCARTADO),
                conEstado(7, 103L, EstadoTiempo.DNS));

        List<FilaClasificacion> filas = ClasificacionService.clasificar(tiempos).getFirst().filas();

        assertThat(filas).extracting(FilaClasificacion::dorsal).containsExactly(2, 1, 3, 4, 5, 6);
        assertThat(filas).extracting(FilaClasificacion::posicion).containsExactly(1, 2, 2, 4, null, null);
        assertThat(filas).extracting(FilaClasificacion::difAnteriorSeg).containsExactly(0L, 180L, 0L, 60L, null, null);
        assertThat(filas).extracting(FilaClasificacion::difPrimeroSeg).containsExactly(0L, 180L, 180L, 240L, null, null);
        assertThat(filas).extracting(FilaClasificacion::condicion)
                .containsExactly("CLASIFICADO", "CLASIFICADO", "CLASIFICADO", "CLASIFICADO", "DNF", "DNF");
        assertThat(filas.getFirst().tiempoTotal()).isEqualTo("0:12:00");
    }

    @Test
    void rn18ClasificaCadaCategoriaPorSeparado() {
        List<ClasificacionCategoria> categorias = ClasificacionService.clasificar(List.of(
                validado(1, 103L, 15 * 60), validado(1000, 111L, 14 * 60), validado(2, 103L, 13 * 60)));

        assertThat(categorias).extracting(ClasificacionCategoria::categoriaId).containsExactly(103L, 111L);
        assertThat(categorias.getFirst().filas()).extracting(FilaClasificacion::dorsal).containsExactly(2, 1);
        assertThat(categorias.get(1).filas().getFirst().posicion()).isEqualTo(1);
    }

    @Test
    void rn19NoSePublicaConTiemposEnRevision() {
        CronometrajeRepository cronometrajes = mock(CronometrajeRepository.class);
        TiempoRepository tiempos = mock(TiempoRepository.class);
        ResultadoPublicadoRepository resultados = mock(ResultadoPublicadoRepository.class);
        Cronometraje cronometraje = new Cronometraje(1L, LocalDate.now(), 5.366, 900);
        cronometraje.cerrar();
        when(cronometrajes.findById(1L)).thenReturn(Optional.of(cronometraje));
        when(tiempos.existsByParticipanteCarreraIdAndEstado(1L, EstadoTiempo.EN_REVISION)).thenReturn(true);

        assertThatThrownBy(() -> new ClasificacionService(cronometrajes, tiempos, resultados).publicar(1L))
                .isInstanceOf(ConflictoException.class);
        verify(resultados, never()).save(any());
    }

    @Test
    void rn19NoSePublicaConElCronometrajeAbierto() {
        CronometrajeRepository cronometrajes = mock(CronometrajeRepository.class);
        when(cronometrajes.findById(1L)).thenReturn(Optional.of(new Cronometraje(1L, LocalDate.now(), 5.366, 900)));

        assertThatThrownBy(() -> new ClasificacionService(cronometrajes, mock(TiempoRepository.class),
                mock(ResultadoPublicadoRepository.class)).publicar(1L)).isInstanceOf(ConflictoException.class);
    }

    @Test
    void misResultadosSonSoloLosDelSubDelToken() {
        ResultadoPublicadoRepository resultados = mock(ResultadoPublicadoRepository.class);
        when(resultados.findByParticipanteKeycloakIdOrderByCarreraId("kc-2")).thenReturn(List.of(
                new ResultadoPublicado(1L, participante(2, 103L), 2, 775L, 35L, 35L, "CLASIFICADO")));
        ClasificacionService servicio = new ClasificacionService(mock(CronometrajeRepository.class),
                mock(TiempoRepository.class), resultados);

        List<ResultadoPropioResponse> mios = servicio.mios("kc-2");

        assertThat(mios).hasSize(1);
        assertThat(mios.getFirst().carreraId()).isEqualTo(1L);
        assertThat(mios.getFirst().posicion()).isEqualTo(2);
        assertThat(mios.getFirst().tiempoTotal()).isEqualTo("0:12:55");
        assertThat(servicio.mios("kc-otro")).isEmpty();
    }

    private static Tiempo validado(int dorsal, Long categoriaId, long segundos) {
        Tiempo tiempo = new Tiempo(participante(dorsal, categoriaId), EstadoTiempo.EN_CARRERA);
        tiempo.registrarLlegada(LARGADA, LARGADA.plusSeconds(segundos), 5.366, List.of(), 0, 1000);
        return tiempo;
    }

    private static Tiempo conEstado(int dorsal, Long categoriaId, EstadoTiempo estado) {
        return new Tiempo(participante(dorsal, categoriaId), estado);
    }

    private static Participante participante(int dorsal, Long categoriaId) {
        return new Participante(1L, (long) dorsal, "kc-" + dorsal, (long) dorsal, dorsal, "Ciclista " + dorsal, categoriaId,
                "Categoría " + categoriaId, LARGADA.toLocalDate(), LARGADA);
    }
}
