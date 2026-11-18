package ar.edu.utnfc.backend.pagos.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import ar.edu.utnfc.backend.pagos.cliente.InscripcionesClient;
import ar.edu.utnfc.backend.pagos.cliente.MercadoPagoClient;
import ar.edu.utnfc.backend.pagos.dto.PagoResponse;
import ar.edu.utnfc.backend.pagos.entity.EstadoPago;
import ar.edu.utnfc.backend.pagos.entity.Pago;
import ar.edu.utnfc.backend.pagos.repository.PagoRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** F06, F07, RN07 y RN08 con Mercado Pago y ms-inscripciones simulados: no hace llamadas reales. */
class PagoServiceTest {

    private static final Long INSCRIPCION_ID = 7L;
    private static final String KC_CICLISTA = "kc-ciclista";
    private static final String MP_PAYMENT_ID = "123456";

    private final PagoRepository pagoRepository = mock(PagoRepository.class);
    private final InscripcionesClient inscripcionesClient = mock(InscripcionesClient.class);
    private final MercadoPagoClient mercadoPagoClient = mock(MercadoPagoClient.class);
    private final PagoService servicio = new PagoService(pagoRepository, inscripcionesClient, mercadoPagoClient);

    private Pago pago;

    @BeforeEach
    void setUp() {
        when(pagoRepository.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        pago = new Pago(INSCRIPCION_ID, KC_CICLISTA, new BigDecimal("15000"), "pref-1", "https://mp/checkout",
                OffsetDateTime.now());
        when(pagoRepository.findFirstByInscripcionIdOrderByIdDesc(INSCRIPCION_ID)).thenReturn(Optional.of(pago));
    }

    // ---------- F06: preferencia ----------

    @Test
    void f06CreaLaPreferenciaYGuardaElPagoPendienteConElEnlace() {
        inscripcionEn("PENDIENTE_PAGO");
        when(pagoRepository.findFirstByInscripcionIdAndEstadoOrderByIdDesc(INSCRIPCION_ID, EstadoPago.PENDIENTE))
                .thenReturn(Optional.empty());
        when(mercadoPagoClient.crearPreferencia(any(), any(), any()))
                .thenReturn(new MercadoPagoClient.Preferencia("pref-9", "https://mp/init-point"));

        PagoResponse creado = servicio.crear(INSCRIPCION_ID, KC_CICLISTA, "token");

        assertThat(creado.estado()).isEqualTo(EstadoPago.PENDIENTE);
        assertThat(creado.linkPago()).isEqualTo("https://mp/init-point");
        assertThat(creado.monto()).isEqualByComparingTo("15000");
        verify(mercadoPagoClient).crearPreferencia(INSCRIPCION_ID, "Inscripción carrera 1 - Elite / Sub23 - dorsal 4",
                new BigDecimal("15000"));
    }

    @Test
    void f06SiYaHayUnCobroPendienteDevuelveElMismoSinCrearOtraPreferencia() {
        inscripcionEn("PENDIENTE_PAGO");
        when(pagoRepository.findFirstByInscripcionIdAndEstadoOrderByIdDesc(INSCRIPCION_ID, EstadoPago.PENDIENTE))
                .thenReturn(Optional.of(pago));

        assertThat(servicio.crear(INSCRIPCION_ID, KC_CICLISTA, "token").linkPago()).isEqualTo("https://mp/checkout");
        verify(mercadoPagoClient, never()).crearPreferencia(any(), any(), any());
    }

    @Test
    void f06SoloSePagaUnaInscripcionPendienteDePago() {
        inscripcionEn("CONFIRMADA");

        assertThatThrownBy(() -> servicio.crear(INSCRIPCION_ID, KC_CICLISTA, "token"))
                .isInstanceOf(ConflictoException.class);
        verify(mercadoPagoClient, never()).crearPreferencia(any(), any(), any());
    }

    @Test
    void f06SiMercadoPagoFallaNoSeGuardaNada() {
        inscripcionEn("PENDIENTE_PAGO");
        when(pagoRepository.findFirstByInscripcionIdAndEstadoOrderByIdDesc(INSCRIPCION_ID, EstadoPago.PENDIENTE))
                .thenReturn(Optional.empty());
        when(mercadoPagoClient.crearPreferencia(any(), any(), any()))
                .thenThrow(new ServicioExternoException("Mercado Pago no pudo crear el cobro"));

        assertThatThrownBy(() -> servicio.crear(INSCRIPCION_ID, KC_CICLISTA, "token"))
                .isInstanceOf(ServicioExternoException.class);
        verify(pagoRepository, never()).save(any());
    }

    // ---------- F07: webhook ----------

    @Test
    void rn07WebhookAprobadoMarcaAprobadoYConfirmaLaInscripcion() {
        mercadoPagoInforma("approved");

        servicio.procesarWebhook("payment", MP_PAYMENT_ID);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.APROBADO);
        assertThat(pago.getMpPaymentId()).isEqualTo(MP_PAYMENT_ID);
        assertThat(pago.isAvisoPendiente()).isFalse();
        verify(inscripcionesClient).confirmar(INSCRIPCION_ID);
    }

    @Test
    void rn07WebhookRechazadoMarcaRechazadoYNoConfirma() {
        mercadoPagoInforma("rejected");

        servicio.procesarWebhook("payment", MP_PAYMENT_ID);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.RECHAZADO);
        verify(inscripcionesClient, never()).confirmar(anyLong());
    }

    @Test
    void rn07WebhookRepetidoNoCambiaNada() {
        mercadoPagoInforma("approved");

        servicio.procesarWebhook("payment", MP_PAYMENT_ID);
        servicio.procesarWebhook("payment", MP_PAYMENT_ID);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.APROBADO);
        verify(inscripcionesClient, times(1)).confirmar(INSCRIPCION_ID);
    }

    @Test
    void rn07WebhookDeUnPagoQueMercadoPagoNoConoceSeIgnora() {
        when(mercadoPagoClient.consultarPago(MP_PAYMENT_ID)).thenReturn(Optional.empty());

        servicio.procesarWebhook("payment", MP_PAYMENT_ID);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.PENDIENTE);
        verify(inscripcionesClient, never()).confirmar(anyLong());
    }

    @Test
    void rn07AvisosQueNoSonDePagosSeIgnoranSinConsultar() {
        servicio.procesarWebhook("merchant_order", "99");

        verify(mercadoPagoClient, never()).consultarPago(any());
    }

    @Test
    void rn08PagoAprobadoSobreInscripcionVencidaQuedaParaReembolso() {
        mercadoPagoInforma("approved");
        doThrow(new ConflictoException("ya no está pendiente")).when(inscripcionesClient).confirmar(INSCRIPCION_ID);

        servicio.procesarWebhook("payment", MP_PAYMENT_ID);

        assertThat(pago.getEstado()).isEqualTo(EstadoPago.APROBADO);
        assertThat(pago.isParaReembolso()).isTrue();
        assertThat(pago.isAvisoPendiente()).isFalse();
    }

    @Test
    void f07SiMsInscripcionesNoRespondeElAvisoSeReintentaDespues() {
        mercadoPagoInforma("approved");
        doThrow(new ServicioNoDisponibleException("no responde", null)).when(inscripcionesClient)
                .confirmar(INSCRIPCION_ID);

        servicio.procesarWebhook("payment", MP_PAYMENT_ID);
        assertThat(pago.isAvisoPendiente()).isTrue();

        // Vuelve ms-inscripciones: la tarea programada reintenta y el aviso queda enviado.
        reset(inscripcionesClient);
        when(pagoRepository.findByAvisoPendienteTrue()).thenReturn(List.of(pago));
        servicio.reintentarAvisos();

        assertThat(pago.isAvisoPendiente()).isFalse();
        verify(inscripcionesClient).confirmar(INSCRIPCION_ID);
    }

    private void inscripcionEn(String estado) {
        when(inscripcionesClient.inscripcion(INSCRIPCION_ID, "token")).thenReturn(new InscripcionesClient.Inscripcion(
                INSCRIPCION_ID, 1L, "Elite / Sub23", 4, new BigDecimal("15000"), estado));
    }

    private void mercadoPagoInforma(String status) {
        when(mercadoPagoClient.consultarPago(MP_PAYMENT_ID)).thenReturn(Optional.of(
                new MercadoPagoClient.PagoMp(MP_PAYMENT_ID, status, String.valueOf(INSCRIPCION_ID))));
    }
}
