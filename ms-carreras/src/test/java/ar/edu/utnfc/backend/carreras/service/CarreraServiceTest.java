package ar.edu.utnfc.backend.carreras.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.carreras.dto.CarreraRequest;
import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.Categoria;
import ar.edu.utnfc.backend.carreras.entity.Circuito;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import ar.edu.utnfc.backend.carreras.entity.Genero;
import ar.edu.utnfc.backend.carreras.entity.Tanda;
import ar.edu.utnfc.backend.carreras.repository.CarreraRepository;
import ar.edu.utnfc.backend.carreras.repository.CategoriaRepository;
import ar.edu.utnfc.backend.carreras.repository.CircuitoRepository;
import ar.edu.utnfc.backend.carreras.repository.TandaRepository;
import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** F03: condiciones para publicar una carrera y para modificarla. */
class CarreraServiceTest {

    private static final Long CARRERA_ID = 1L;

    private final CarreraRepository carreraRepository = mock(CarreraRepository.class);
    private final CategoriaRepository categoriaRepository = mock(CategoriaRepository.class);
    private final TandaRepository tandaRepository = mock(TandaRepository.class);
    private final CarreraService servicio = new CarreraService(carreraRepository, mock(CircuitoRepository.class),
            categoriaRepository, tandaRepository);

    private Carrera carrera;
    private Categoria elite;

    @BeforeEach
    void setUp() {
        carrera = new Carrera(new Circuito("Parque"), "Carrera", LocalDate.now().plusDays(10), BigDecimal.TEN, 120);
        ReflectionTestUtils.setField(carrera, "id", CARRERA_ID);
        elite = new Categoria(carrera, "Elite / Sub23", Genero.M, 19, 29, 1, 99);
        when(carreraRepository.findById(CARRERA_ID)).thenReturn(Optional.of(carrera));
    }

    @Test
    void publicaSiTieneCategoriasConTanda() {
        elite.setTanda(new Tanda(carrera, 1, LocalTime.of(8, 0)));
        when(categoriaRepository.findByCarreraIdOrderById(CARRERA_ID)).thenReturn(List.of(elite));
        when(tandaRepository.countByCarreraId(CARRERA_ID)).thenReturn(1L);

        assertThat(servicio.publicar(CARRERA_ID).estado()).isEqualTo(EstadoCarrera.PUBLICADA);
    }

    @Test
    void noPublicaSinCategorias() {
        when(categoriaRepository.findByCarreraIdOrderById(CARRERA_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> servicio.publicar(CARRERA_ID)).isInstanceOf(ReglaDeNegocioException.class);
        assertThat(carrera.getEstado()).isEqualTo(EstadoCarrera.BORRADOR);
    }

    @Test
    void noPublicaSinTandas() {
        when(categoriaRepository.findByCarreraIdOrderById(CARRERA_ID)).thenReturn(List.of(elite));
        when(tandaRepository.countByCarreraId(CARRERA_ID)).thenReturn(0L);

        assertThatThrownBy(() -> servicio.publicar(CARRERA_ID)).isInstanceOf(ReglaDeNegocioException.class);
    }

    @Test
    void noPublicaConCategoriasSinTanda() {
        when(categoriaRepository.findByCarreraIdOrderById(CARRERA_ID)).thenReturn(List.of(elite));
        when(tandaRepository.countByCarreraId(CARRERA_ID)).thenReturn(1L);

        assertThatThrownBy(() -> servicio.publicar(CARRERA_ID))
                .isInstanceOf(ReglaDeNegocioException.class)
                .hasMessageContaining("Elite / Sub23");
    }

    @Test
    void noPublicaDosVeces() {
        carrera.setEstado(EstadoCarrera.PUBLICADA);

        assertThatThrownBy(() -> servicio.publicar(CARRERA_ID)).isInstanceOf(ConflictoException.class);
    }

    @Test
    void noModificaUnaCarreraPublicada() {
        carrera.setEstado(EstadoCarrera.PUBLICADA);
        CarreraRequest cambios = new CarreraRequest(1L, "Otro nombre", LocalDate.now().plusDays(20),
                BigDecimal.ONE, 90);

        assertThatThrownBy(() -> servicio.modificar(CARRERA_ID, cambios)).isInstanceOf(ConflictoException.class);
        assertThat(carrera.getNombre()).isEqualTo("Carrera");
    }
}
