package ar.edu.utnfc.backend.pagos.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** RestClient con URL y timeout para cada servicio con el que habla ms-pagos. */
@Configuration
public class ClientesConfig {

    /** Mercado Pago: el access token va en un header fijo. Nunca se escribe en el log. */
    @Bean
    public RestClient mercadoPagoRestClient(@Value("${mercadopago.url}") String url,
            @Value("${mercadopago.access-token}") String accessToken,
            @Value("${mercadopago.timeout}") Duration timeout) {
        return RestClient.builder().baseUrl(url).requestFactory(conTimeout(timeout))
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .build();
    }

    /** ms-inscripciones y el endpoint de tokens de Keycloak (misma red interna, mismo timeout). */
    @Bean
    public RestClient inscripcionesRestClient(@Value("${ms-inscripciones.url}") String url,
            @Value("${ms-inscripciones.timeout}") Duration timeout) {
        return RestClient.builder().baseUrl(url).requestFactory(conTimeout(timeout)).build();
    }

    private static SimpleClientHttpRequestFactory conTimeout(Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return factory;
    }
}
