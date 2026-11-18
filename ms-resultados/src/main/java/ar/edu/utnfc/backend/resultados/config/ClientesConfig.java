package ar.edu.utnfc.backend.resultados.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/** RestClient con URL y timeout para ms-carreras, ms-inscripciones y Keycloak: si no contestan a tiempo, 503. */
@Configuration
public class ClientesConfig {

    @Bean
    public RestClient carrerasRestClient(@Value("${ms-carreras.url}") String url,
            @Value("${servicios-timeout}") Duration timeout) {
        return RestClient.builder().baseUrl(url).requestFactory(conTimeout(timeout)).build();
    }

    @Bean
    public RestClient inscripcionesRestClient(@Value("${ms-inscripciones.url}") String url,
            @Value("${servicios-timeout}") Duration timeout) {
        return RestClient.builder().baseUrl(url).requestFactory(conTimeout(timeout)).build();
    }

    @Bean
    public RestClient keycloakRestClient(@Value("${keycloak.token-url}") String tokenUrl,
            @Value("${servicios-timeout}") Duration timeout) {
        return RestClient.builder().baseUrl(tokenUrl).requestFactory(conTimeout(timeout)).build();
    }

    private static SimpleClientHttpRequestFactory conTimeout(Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return factory;
    }
}
