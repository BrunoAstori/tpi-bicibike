package ar.edu.utnfc.backend.carreras.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.carreras.dto.CategoriaRequest;
import ar.edu.utnfc.backend.carreras.dto.CategoriaResponse;
import ar.edu.utnfc.backend.carreras.entity.Carrera;
import ar.edu.utnfc.backend.carreras.entity.Categoria;
import ar.edu.utnfc.backend.carreras.entity.Circuito;
import ar.edu.utnfc.backend.carreras.entity.EstadoCarrera;
import ar.edu.utnfc.backend.carreras.entity.Genero;
import ar.edu.utnfc.backend.carreras.repository.CarreraRepository;
import ar.edu.utnfc.backend.carreras.repository.CategoriaRepository;
import ar.edu.utnfc.backend.carreras.repository.CircuitoRepository;
import ar.edu.utnfc.backend.carreras.repository.TandaRepository;
import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** D22: categorías del mismo género sin edades superpuestas en la misma carrera. */
class CategoriaServiceTest {

    private static final Long CARRERA_ID = 1L;

    private final CarreraRepository carreraRepository = mock(CarreraRepository.class);
    private final CategoriaRepository categoriaRepository = mock(CategoriaRepository.class);
    private final CarreraService carreraService = new CarreraService(carreraRepository,
            mock(CircuitoRepository.class), categoriaRepository, mock(TandaRepository.class));
    private final CategoriaService servicio = new CategoriaService(categoriaRepository, carreraService);

    private Carrera carrera;
    private Categoria elite;

    @BeforeEach
    void setUp() {
        carrera = new Carrera(new Circuito("Parque"), "Carrera", LocalDate.now().plusDays(10), BigDecimal.TEN, 120);
        ReflectionTestUtils.setField(carrera, "id", CARRERA_ID);
        elite = new Categoria(carrera, "Elite / Sub23", Genero.M, 19, 29, 1, 99);
        ReflectionTestUtils.setField(elite, "id", 10L);

        when(carreraRepository.findById(CARRERA_ID)).thenReturn(Optional.of(carrera));
        when(categoriaRepository.findByCarreraIdOrderById(CARRERA_ID)).thenReturn(List.of(elite));
        when(categoriaRepository.findById(10L)).thenReturn(Optional.of(elite));
        when(categoriaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void rechazaRangoSuperpuestoDelMismoGenero() {
        // 25-32 pisa a Elite (19-29) en las edades 25 a 29.
        CategoriaRequest superpuesta = new CategoriaRequest("Sub30", Genero.M, 25, 32, 700, 749);

        assertThatThrownBy(() -> servicio.crear(CARRERA_ID, superpuesta))
                .isInstanceOf(ReglaDeNegocioException.class)
                .hasMessageContaining("Elite / Sub23");
        verify(categoriaRepository, never()).save(any());
    }

    @Test
    void rechazaRangoQueSoloComparteUnExtremo() {
        // 29 está en los dos rangos: también es superposición.
        CategoriaRequest borde = new CategoriaRequest("Master", Genero.M, 29, 34, 100, 149);

        assertThatThrownBy(() -> servicio.crear(CARRERA_ID, borde)).isInstanceOf(ReglaDeNegocioException.class);
    }

    @Test
    void aceptaRangoContiguo() {
        CategoriaRequest contigua = new CategoriaRequest("Master A1", Genero.M, 30, 34, 100, 149);

        CategoriaResponse creada = servicio.crear(CARRERA_ID, contigua);

        assertThat(creada.nombre()).isEqualTo("Master A1");
    }

    @Test
    void aceptaMismoRangoDeOtroGenero() {
        CategoriaRequest damas = new CategoriaRequest("Damas Elite", Genero.F, 15, 34, 1000, 1029);

        CategoriaResponse creada = servicio.crear(CARRERA_ID, damas);

        assertThat(creada.genero()).isEqualTo(Genero.F);
    }

    @Test
    void alModificarNoSeComparaConsigoMisma() {
        CategoriaRequest mismoRango = new CategoriaRequest("Elite", Genero.M, 19, 29, 1, 99);

        CategoriaResponse modificada = servicio.modificar(CARRERA_ID, 10L, mismoRango);

        assertThat(modificada.nombre()).isEqualTo("Elite");
    }

    @Test
    void noSeModificaUnaCategoriaDeCarreraPublicada() {
        carrera.setEstado(EstadoCarrera.PUBLICADA);
        CategoriaRequest request = new CategoriaRequest("Elite", Genero.M, 19, 29, 1, 99);

        assertThatThrownBy(() -> servicio.modificar(CARRERA_ID, 10L, request)).isInstanceOf(ConflictoException.class);
    }
}
