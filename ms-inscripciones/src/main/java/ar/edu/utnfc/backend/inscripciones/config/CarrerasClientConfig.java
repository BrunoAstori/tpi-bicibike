package ar.edu.utnfc.backend.inscripciones.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class CarrerasClientConfig {

    /** RestClient con la URL y el timeout de ms-carreras: si no contesta a tiempo, la inscripción no se crea (503). */
    @Bean
    public RestClient carrerasRestClient(@Value("${ms-carreras.url}") String url,
            @Value("${ms-carreras.timeout}") Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
}
