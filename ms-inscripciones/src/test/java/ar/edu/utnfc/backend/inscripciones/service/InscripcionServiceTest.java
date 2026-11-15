package ar.edu.utnfc.backend.inscripciones.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import ar.edu.utnfc.backend.inscripciones.cliente.CarrerasClient;
import ar.edu.utnfc.backend.inscripciones.dto.InscripcionResponse;
import ar.edu.utnfc.backend.inscripciones.entity.Ciclista;
import ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion;
import ar.edu.utnfc.backend.inscripciones.entity.Genero;
import ar.edu.utnfc.backend.inscripciones.entity.Inscripcion;
import ar.edu.utnfc.backend.inscripciones.repository.CiclistaRepository;
import ar.edu.utnfc.backend.inscripciones.repository.InscripcionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

/** Reglas RN01–RN06, RN08, RN09 y RN20 con ms-carreras simulado: no hace llamadas reales. */
class InscripcionServiceTest {

    private static final String KC_CICLISTA = "kc-ciclista";
    private static final Long CARRERA_ID = 3L;
    private static final LocalTime HORA_TANDA = LocalTime.of(9, 0);

    private final InscripcionRepository inscripcionRepository = mock(InscripcionRepository.class);
    private final CiclistaRepository ciclistaRepository = mock(CiclistaRepository.class);
    private final CarrerasClient carrerasClient = mock(CarrerasClient.class);
    // Parámetros de negocio de docs/00: cierre 24 h, vencimiento 48 h, reembolso con 72 h, edad al 31/12.
    private final InscripcionService servicio =
            new InscripcionService(inscripcionRepository, ciclistaRepository, carrerasClient, 24, 48, 72, "12-31");

    private Ciclista ciclista;

    @BeforeEach
    void setUp() {
        ciclista = ciclista(KC_CICLISTA, 1L, LocalDate.of(2000, 3, 15), Genero.M);
        when(ciclistaRepository.findByKeycloakId(KC_CICLISTA)).thenReturn(Optional.of(ciclista));
        carreraPublicadaEn(LocalDate.now().plusDays(10));
        when(carrerasClient.categorias(CARRERA_ID)).thenReturn(List.of(
                new CarrerasClient.Categoria(301L, 3L, "Elite / Sub23", Genero.M, 19, 29, 1, 99),
                new CarrerasClient.Categoria(311L, 4L, "Damas Elite", Genero.F, 15, 34, 1000, 1029)));
        when(carrerasClient.tandas(CARRERA_ID)).thenReturn(List.of(
                new CarrerasClient.Tanda(3L, HORA_TANDA), new CarrerasClient.Tanda(4L, LocalTime.of(9, 5))));
        when(inscripcionRepository.saveAndFlush(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
    }

    // ---------- F05: inscripción ----------

    @Test
    void inscribePendienteDePagoConCategoriaDorsalYVencimientoA48Horas() {
        InscripcionResponse inscripcion = servicio.inscribir(KC_CICLISTA, CARRERA_ID);

        assertThat(inscripcion.estado()).isEqualTo(EstadoInscripcion.PENDIENTE_PAGO);
        assertThat(inscripcion.categoriaId()).isEqualTo(301L);
        assertThat(inscripcion.categoriaNombre()).isEqualTo("Elite / Sub23");
        assertThat(inscripcion.dorsal()).isEqualTo(1);
        assertThat(inscripcion.precio()).isEqualByComparingTo("25000");
        assertThat(inscripcion.largada()).isEqualTo(largada(LocalDate.now().plusDays(10)));
        assertThat(inscripcion.venceEn()).isCloseTo(OffsetDateTime.now().plusHours(48), within(1, ChronoUnit.MINUTES));
    }

    @Test
    void rn01RechazaCarreraNoPublicada() {
        when(carrerasClient.carrera(CARRERA_ID)).thenReturn(new CarrerasClient.Carrera(CARRERA_ID, "Borrador",
                LocalDate.now().plusDays(10), new BigDecimal("25000"), "BORRADOR"));

        assertThatThrownBy(() -> servicio.inscribir(KC_CICLISTA, CARRERA_ID)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("no está publicada");
        verify(inscripcionRepository, never()).saveAndFlush(any());
    }

    @Test
    void rn01RechazaSiFaltanMenosDe24HorasParaLaLargada() {
        carreraPublicadaEn(LocalDate.now());   // larga hoy a las 9: el cierre fue ayer a las 9

        assertThatThrownBy(() -> servicio.inscribir(KC_CICLISTA, CARRERA_ID)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("cierran 24 h");
    }

    @Test
    void rn02RechazaSinPerfil() {
        when(ciclistaRepository.findByKeycloakId("kc-sin-perfil")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> servicio.inscribir("kc-sin-perfil", CARRERA_ID))
                .isInstanceOf(ReglaDeNegocioException.class).hasMessageContaining("Perfil incompleto");
    }

    @Test
    void rn02RechazaPerfilSinFechaDeNacimiento() {
        Ciclista incompleto = ciclista("kc-incompleto", 2L, null, Genero.M);
        when(ciclistaRepository.findByKeycloakId("kc-incompleto")).thenReturn(Optional.of(incompleto));

        assertThatThrownBy(() -> servicio.inscribir("kc-incompleto", CARRERA_ID))
                .isInstanceOf(ReglaDeNegocioException.class);
    }

    @Test
    void rn03RechazaInscripcionDuplicada() {
        when(inscripcionRepository.existsByCarreraIdAndCiclistaIdAndEstadoIn(CARRERA_ID, 1L, EstadoInscripcion.ACTIVOS))
                .thenReturn(true);

        assertThatThrownBy(() -> servicio.inscribir(KC_CICLISTA, CARRERA_ID)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("Ya tiene una inscripción activa");
        verify(inscripcionRepository, never()).saveAndFlush(any());
    }

    @Test
    void rn04AsignaLaCategoriaPorGeneroYEdadAl31DeDiciembre() {
        int anio = LocalDate.now().plusDays(10).getYear();
        // Cumple 15 el 31/12 del año de la carrera, aunque hoy tenga 14: Damas Elite (15–34).
        Ciclista ciclista15 = ciclista("kc-15", 5L, LocalDate.of(anio - 15, 12, 31), Genero.F);
        when(ciclistaRepository.findByKeycloakId("kc-15")).thenReturn(Optional.of(ciclista15));

        InscripcionResponse inscripcion = servicio.inscribir("kc-15", CARRERA_ID);

        assertThat(inscripcion.categoriaNombre()).isEqualTo("Damas Elite");
        assertThat(inscripcion.dorsal()).isEqualTo(1000);
        assertThat(inscripcion.largada().toLocalTime()).isEqualTo(LocalTime.of(9, 5));
    }

    @Test
    void rn04LaFechaDeCorteSaleDeLaConfiguracion() {
        int anio = LocalDate.now().plusDays(10).getYear();
        Ciclista ciclista15 = ciclista("kc-15", 5L, LocalDate.of(anio - 15, 12, 31), Genero.F);
        when(ciclistaRepository.findByKeycloakId("kc-15")).thenReturn(Optional.of(ciclista15));
        // Con corte el 1/1 todavía tiene 14 (cumple 15 el 31/12): no hay categoría.
        InscripcionService corteEnEnero =
                new InscripcionService(inscripcionRepository, ciclistaRepository, carrerasClient, 24, 48, 72, "01-01");

        assertThatThrownBy(() -> corteEnEnero.inscribir("kc-15", CARRERA_ID))
                .isInstanceOf(ReglaDeNegocioException.class).hasMessageContaining("14 años al " + anio + "-01-01");
    }

    @Test
    void rn04RechazaSiNoHayCategoriaParaElCiclista() {
        Ciclista menor = ciclista("kc-menor", 3L, LocalDate.now().minusYears(12), Genero.M);
        when(ciclistaRepository.findByKeycloakId("kc-menor")).thenReturn(Optional.of(menor));

        assertThatThrownBy(() -> servicio.inscribir("kc-menor", CARRERA_ID))
                .isInstanceOf(ReglaDeNegocioException.class).hasMessageContaining("no tiene categoría");
    }

    @Test
    void rn05AsignaElSiguienteDorsalLibreDelRango() {
        when(inscripcionRepository.findDorsales(CARRERA_ID, EstadoInscripcion.ACTIVOS)).thenReturn(List.of(1, 2, 4));

        assertThat(servicio.inscribir(KC_CICLISTA, CARRERA_ID).dorsal()).isEqualTo(3);
    }

    @Test
    void rn05RechazaSiSeAgotaronLosDorsales() {
        when(carrerasClient.categorias(CARRERA_ID)).thenReturn(List.of(
                new CarrerasClient.Categoria(301L, 3L, "Elite / Sub23", Genero.M, 19, 29, 1, 2)));
        when(inscripcionRepository.findDorsales(CARRERA_ID, EstadoInscripcion.ACTIVOS)).thenReturn(List.of(1, 2));

        assertThatThrownBy(() -> servicio.inscribir(KC_CICLISTA, CARRERA_ID)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("No quedan dorsales");
    }

    @Test
    void siMsCarrerasNoRespondeNoSeGuardaNada() {
        when(carrerasClient.carrera(CARRERA_ID)).thenThrow(new ServicioNoDisponibleException("ms-carreras no responde"));

        assertThatThrownBy(() -> servicio.inscribir(KC_CICLISTA, CARRERA_ID))
                .isInstanceOf(ServicioNoDisponibleException.class);
        verify(inscripcionRepository, never()).saveAndFlush(any());
    }

    @Test
    void inscripcionSimultaneaQueChocaContraElIndiceUnicoDevuelveConflicto() {
        // La otra inscripción pasó los mismos controles y se guardó primero: el índice único rechaza esta.
        when(inscripcionRepository.saveAndFlush(any()))
                .thenThrow(new DataIntegrityViolationException("ux_inscripcion_activa_dorsal"));

        assertThatThrownBy(() -> servicio.inscribir(KC_CICLISTA, CARRERA_ID)).isInstanceOf(ConflictoException.class)
                .hasMessageContaining("simultánea");
    }

    // ---------- F08: vencimiento ----------

    @Test
    void rn06SiLaCarreraEstaCercaVenceAlCierreDeInscripciones() {
        carreraPublicadaEn(LocalDate.now().plusDays(2));   // el cierre (mañana a las 9) llega antes que las 48 h

        InscripcionResponse inscripcion = servicio.inscribir(KC_CICLISTA, CARRERA_ID);

        assertThat(inscripcion.venceEn()).isEqualTo(largada(LocalDate.now().plusDays(2)).minusHours(24));
    }

    @Test
    void rn06VenceLasImpagasConElPlazoCumplido() {
        Inscripcion impaga = inscripcion(OffsetDateTime.now().plusDays(5));
        when(inscripcionRepository.findByEstadoAndVenceEnBefore(any(), any())).thenReturn(List.of(impaga));

        servicio.vencerImpagas();

        assertThat(impaga.getEstado()).isEqualTo(EstadoInscripcion.VENCIDA);
    }

    // ---------- F07: confirmación por pago ----------

    @Test
    void rn08ConfirmaUnaPendiente() {
        Inscripcion pendiente = guardada(inscripcion(OffsetDateTime.now().plusDays(5)));

        assertThat(servicio.confirmar(pendiente.getId()).estado()).isEqualTo(EstadoInscripcion.CONFIRMADA);
    }

    @Test
    void rn08ConfirmarDosVecesNoCambiaNada() {
        Inscripcion confirmada = guardada(inscripcion(OffsetDateTime.now().plusDays(5)));
        confirmada.confirmar();

        assertThat(servicio.confirmar(confirmada.getId()).estado()).isEqualTo(EstadoInscripcion.CONFIRMADA);
    }

    @Test
    void rn08NoReactivaUnaVencida() {
        Inscripcion vencida = guardada(inscripcion(OffsetDateTime.now().plusDays(5)));
        vencida.vencer();

        assertThatThrownBy(() -> servicio.confirmar(vencida.getId())).isInstanceOf(ConflictoException.class);
        assertThat(vencida.getEstado()).isEqualTo(EstadoInscripcion.VENCIDA);
    }

    // ---------- F09: cancelación ----------

    @Test
    void rn09ConfirmadaConMasDe72HorasSeCancelaConReembolso() {
        Inscripcion confirmada = guardada(inscripcion(OffsetDateTime.now().plusHours(100)));
        confirmada.confirmar();

        InscripcionResponse cancelada = servicio.cancelar(confirmada.getId(), KC_CICLISTA);

        assertThat(cancelada.estado()).isEqualTo(EstadoInscripcion.CANCELADA);
        assertThat(cancelada.conReembolso()).isTrue();
        assertThat(cancelada.fechaCancelacion()).isNotNull();
    }

    @Test
    void rn09ConfirmadaConMenosDe72HorasSeCancelaSinReembolso() {
        Inscripcion confirmada = guardada(inscripcion(OffsetDateTime.now().plusHours(10)));
        confirmada.confirmar();

        InscripcionResponse cancelada = servicio.cancelar(confirmada.getId(), KC_CICLISTA);

        assertThat(cancelada.estado()).isEqualTo(EstadoInscripcion.CANCELADA);
        assertThat(cancelada.conReembolso()).isFalse();
    }

    @Test
    void rn09PendienteDePagoSeCancelaSinReembolso() {
        Inscripcion pendiente = guardada(inscripcion(OffsetDateTime.now().plusHours(100)));

        assertThat(servicio.cancelar(pendiente.getId(), KC_CICLISTA).conReembolso()).isFalse();
    }

    @Test
    void rn09NoSeCancelaDespuesDeLaLargada() {
        Inscripcion confirmada = guardada(inscripcion(OffsetDateTime.now().minusMinutes(5)));
        confirmada.confirmar();

        assertThatThrownBy(() -> servicio.cancelar(confirmada.getId(), KC_CICLISTA))
                .isInstanceOf(ConflictoException.class).hasMessageContaining("ya largó");
        assertThat(confirmada.getEstado()).isEqualTo(EstadoInscripcion.CONFIRMADA);
    }

    @Test
    void rn09NoSeCancelaDosVeces() {
        Inscripcion inscripcion = guardada(inscripcion(OffsetDateTime.now().plusHours(100)));
        servicio.cancelar(inscripcion.getId(), KC_CICLISTA);

        assertThatThrownBy(() -> servicio.cancelar(inscripcion.getId(), KC_CICLISTA))
                .isInstanceOf(ConflictoException.class);
    }

    // ---------- RN20: propiedad ----------

    @Test
    void rn20UnCiclistaNoVeNiCancelaLaInscripcionDeOtro() {
        Inscripcion ajena = guardada(inscripcion(OffsetDateTime.now().plusHours(100)));

        assertThatThrownBy(() -> servicio.obtener(ajena.getId(), "kc-otro", false))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> servicio.cancelar(ajena.getId(), "kc-otro"))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void rn20ElOrganizadorVeCualquierInscripcion() {
        Inscripcion ajena = guardada(inscripcion(OffsetDateTime.now().plusHours(100)));

        assertThat(servicio.obtener(ajena.getId(), "kc-organizador", true).id()).isEqualTo(ajena.getId());
    }

    // ---------- Ayudantes ----------

    private void carreraPublicadaEn(LocalDate fecha) {
        when(carrerasClient.carrera(CARRERA_ID)).thenReturn(
                new CarrerasClient.Carrera(CARRERA_ID, "Gran Fondo", fecha, new BigDecimal("25000"), "PUBLICADA"));
    }

    private static OffsetDateTime largada(LocalDate fecha) {
        return LocalDateTime.of(fecha, HORA_TANDA).atZone(ZoneId.systemDefault()).toOffsetDateTime();
    }

    private static Ciclista ciclista(String keycloakId, Long id, LocalDate nacimiento, Genero genero) {
        Ciclista c = new Ciclista(keycloakId, keycloakId + "@test");
        c.modificar("doc-" + id, "Nombre", "Apellido", nacimiento, genero);
        ReflectionTestUtils.setField(c, "id", id);
        return c;
    }

    /** Inscripción PENDIENTE_PAGO del ciclista del token, con la largada indicada. */
    private Inscripcion inscripcion(OffsetDateTime largada) {
        OffsetDateTime ahora = OffsetDateTime.now();
        return new Inscripcion(ciclista, CARRERA_ID, 301L, "Elite / Sub23", largada.toLocalDate(), largada,
                new BigDecimal("25000"), 1, ahora, ahora.plusHours(48));
    }

    private Inscripcion guardada(Inscripcion inscripcion) {
        ReflectionTestUtils.setField(inscripcion, "id", 50L);
        when(inscripcionRepository.findById(anyLong())).thenReturn(Optional.of(inscripcion));
        return inscripcion;
    }
}
