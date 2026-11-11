package ar.edu.utnfc.backend.carreras.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.carreras.cliente.OsrmClient;
import ar.edu.utnfc.backend.carreras.cliente.RutaOsrm;
import ar.edu.utnfc.backend.carreras.dto.CircuitoRequest;
import ar.edu.utnfc.backend.carreras.dto.CircuitoResponse;
import ar.edu.utnfc.backend.carreras.dto.PuntoControlResponse;
import ar.edu.utnfc.backend.carreras.dto.PuntoRequest;
import ar.edu.utnfc.backend.carreras.entity.Circuito;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import ar.edu.utnfc.backend.carreras.entity.TipoPunto;
import ar.edu.utnfc.backend.carreras.repository.CarreraRepository;
import ar.edu.utnfc.backend.carreras.repository.CircuitoRepository;
import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** RN10: el circuito se traza con OSRM y, si OSRM falla, no se guarda. */
class CircuitoServiceTest {

    private final CircuitoRepository circuitoRepository = mock(CircuitoRepository.class);
    private final CarreraRepository carreraRepository = mock(CarreraRepository.class);
    private final OsrmClient osrmClient = mock(OsrmClient.class);
    private final CircuitoService servicio = new CircuitoService(circuitoRepository, carreraRepository, osrmClient);

    private final PuntoRequest salida = new PuntoRequest(-31.428116, -64.187623);
    private final PuntoRequest checkpoint = new PuntoRequest(-31.432679, -64.179404);
    private final CircuitoRequest cerrado = new CircuitoRequest("Parque", List.of(salida, checkpoint, salida));

    @BeforeEach
    void setUp() {
        when(circuitoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void asignaLosTiposPorOrdenYGuardaLaDistanciaEnKm() {
        when(osrmClient.trazar(cerrado.puntos())).thenReturn(new RutaOsrm(5366.2, "abc"));

        CircuitoResponse creado = servicio.crear(cerrado);

        assertThat(creado.puntos()).extracting(PuntoControlResponse::tipo)
                .containsExactly(TipoPunto.SALIDA, TipoPunto.CHECKPOINT, TipoPunto.LLEGADA);
        assertThat(creado.puntos()).extracting(PuntoControlResponse::orden).containsExactly(1, 2, 3);
        assertThat(creado.distanciaKm()).isEqualTo(5.366);
        assertThat(creado.trazado()).isEqualTo("abc");
    }

    @Test
    void exigeSalidaYLlegada() {
        CircuitoRequest unSoloPunto = new CircuitoRequest("Parque", List.of(salida));

        assertThatThrownBy(() -> servicio.crear(unSoloPunto)).isInstanceOf(ReglaDeNegocioException.class);
        verifyNoInteractions(osrmClient);
    }

    @Test
    void siOsrmFallaNoGuardaElCircuito() {
        when(osrmClient.trazar(cerrado.puntos())).thenThrow(new ServicioExternoException("OSRM no respondió"));

        assertThatThrownBy(() -> servicio.crear(cerrado)).isInstanceOf(ServicioExternoException.class);
        verify(circuitoRepository, never()).save(any());
    }

    @Test
    void rechazaUnRecorridoDeDistanciaCero() {
        CircuitoRequest idaYVueltaAlMismoPunto = new CircuitoRequest("Parque", List.of(salida, salida));
        when(osrmClient.trazar(idaYVueltaAlMismoPunto.puntos())).thenReturn(new RutaOsrm(0, "x"));

        assertThatThrownBy(() -> servicio.crear(idaYVueltaAlMismoPunto)).isInstanceOf(ReglaDeNegocioException.class);
        verify(circuitoRepository, never()).save(any());
    }

    @Test
    void noModificaUnCircuitoConCarrerasPublicadas() {
        when(circuitoRepository.findById(1L)).thenReturn(Optional.of(new Circuito("Parque")));
        when(carreraRepository.existsByCircuitoIdAndEstado(1L, EstadoCarrera.PUBLICADA)).thenReturn(true);

        assertThatThrownBy(() -> servicio.modificar(1L, cerrado)).isInstanceOf(ConflictoException.class);
        verifyNoInteractions(osrmClient);
    }
}
