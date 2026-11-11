package ar.edu.utnfc.backend.carreras.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
public class OsrmConfig {

    /** RestClient con la URL y el timeout de OSRM: si no contesta a tiempo, el circuito no se crea (RN10). */
    @Bean
    public RestClient osrmRestClient(@Value("${osrm.url}") String url, @Value("${osrm.timeout}") Duration timeout) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);
        return RestClient.builder().baseUrl(url).requestFactory(factory).build();
    }
}
