package ar.edu.utnfc.backend.resultados.cliente;

import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Carrera (endpoint público) y circuito con sus puntos de control (rol SERVICIO) de ms-carreras. */
@Component
public class CarrerasClient {

    private final RestClient carrerasRestClient;
    private final TokenServicioClient tokenServicio;

    public CarrerasClient(RestClient carrerasRestClient, TokenServicioClient tokenServicio) {
        this.carrerasRestClient = carrerasRestClient;
        this.tokenServicio = tokenServicio;
    }

    public Carrera carrera(Long id) {
        try {
            return carrerasRestClient.get().uri("/api/carreras/{id}", id).retrieve().body(Carrera.class);
        } catch (RestClientException ex) {
            throw new ServicioNoDisponibleException("ms-carreras no responde; intente más tarde", ex);
        }
    }

    public Circuito circuito(Long id) {
        try {
            return carrerasRestClient.get().uri("/api/circuitos/{id}", id)
                    .header(HttpHeaders.AUTHORIZATION, tokenServicio.token())
                    .retrieve().body(Circuito.class);
        } catch (RestClientException ex) {
            throw new ServicioNoDisponibleException("ms-carreras o Keycloak no responden; intente más tarde", ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Carrera(Long id, LocalDate fecha, int tiempoLimiteMin, Long circuitoId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Circuito(Long id, double distanciaKm, List<Punto> puntos) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Punto(int orden, String tipo, double latitud, double longitud) {
    }
}
