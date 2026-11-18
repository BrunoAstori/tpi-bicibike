package ar.edu.utnfc.backend.pagos.cliente;

import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** API REST de Mercado Pago (sandbox): crear la preferencia de cobro y consultar un pago. */
@Component
public class MercadoPagoClient {

    private final RestClient mercadoPagoRestClient;
    private final String notificationUrl;
    private final String backUrl;

    public MercadoPagoClient(RestClient mercadoPagoRestClient,
            @Value("${mercadopago.notification-url}") String notificationUrl,
            @Value("${mercadopago.back-url}") String backUrl) {
        this.mercadoPagoRestClient = mercadoPagoRestClient;
        this.notificationUrl = notificationUrl;
        this.backUrl = backUrl;
    }

    /** F06: preferencia de Checkout Pro. external_reference = id de inscripción, para reconocer el pago en el webhook. */
    public Preferencia crearPreferencia(Long inscripcionId, String titulo, BigDecimal monto) {
        Map<String, Object> cuerpo = Map.of(
                "items", List.of(Map.of("title", titulo, "quantity", 1, "unit_price", monto, "currency_id", "ARS")),
                "external_reference", String.valueOf(inscripcionId),
                "notification_url", notificationUrl,
                "back_urls", Map.of("success", backUrl, "failure", backUrl, "pending", backUrl));
        try {
            return mercadoPagoRestClient.post().uri("/checkout/preferences").body(cuerpo)
                    .retrieve().body(Preferencia.class);
        } catch (RestClientException ex) {
            throw new ServicioExternoException("Mercado Pago no pudo crear el cobro; intente más tarde", ex);
        }
    }

    /** RN07: el estado real del pago se consulta a Mercado Pago. Vacío si Mercado Pago no lo conoce. */
    public Optional<PagoMp> consultarPago(String mpPaymentId) {
        try {
            return Optional.ofNullable(mercadoPagoRestClient.get().uri("/v1/payments/{id}", mpPaymentId)
                    .retrieve().body(PagoMp.class));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (RestClientException ex) {
            throw new ServicioExternoException("Mercado Pago no respondió la consulta del pago " + mpPaymentId, ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Preferencia(String id, @JsonProperty("init_point") String initPoint) {
    }

    /** status: approved, rejected, cancelled, pending, in_process... */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PagoMp(String id, String status, @JsonProperty("external_reference") String externalReference) {
    }
}
