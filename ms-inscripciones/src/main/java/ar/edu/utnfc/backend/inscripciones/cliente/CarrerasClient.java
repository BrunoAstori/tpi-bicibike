package ar.edu.utnfc.backend.inscripciones.cliente;

import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import ar.edu.utnfc.backend.inscripciones.entity.Genero;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Consulta a ms-carreras los datos que hacen falta para inscribir (endpoints públicos, sin token).
 * Los records de abajo son copias locales de lo que se usa: no se comparten DTOs entre servicios.
 */
@Component
public class CarrerasClient {

    private final RestClient carrerasRestClient;

    public CarrerasClient(RestClient carrerasRestClient) {
        this.carrerasRestClient = carrerasRestClient;
    }

    public Carrera carrera(Long carreraId) {
        return consultar("/api/carreras/{id}", new ParameterizedTypeReference<>() { }, carreraId);
    }

    public List<Categoria> categorias(Long carreraId) {
        return consultar("/api/carreras/{id}/categorias", new ParameterizedTypeReference<>() { }, carreraId);
    }

    public List<Tanda> tandas(Long carreraId) {
        return consultar("/api/carreras/{id}/tandas", new ParameterizedTypeReference<>() { }, carreraId);
    }

    private <T> T consultar(String uri, ParameterizedTypeReference<T> tipo, Long carreraId) {
        try {
            return carrerasRestClient.get().uri(uri, carreraId).retrieve().body(tipo);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new RecursoNoEncontradoException("No existe la carrera " + carreraId);
        } catch (RestClientException ex) {
            // Timeout, sin conexión o error de ms-carreras: no se registra nada a medias.
            throw new ServicioNoDisponibleException("ms-carreras no responde; intente más tarde", ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Carrera(Long id, String nombre, LocalDate fecha, BigDecimal precio, String estado) {

        public boolean publicada() {
            return "PUBLICADA".equals(estado);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Categoria(Long id, Long tandaId, String nombre, Genero genero, int edadMin, int edadMax,
            int dorsalDesde, int dorsalHasta) {

        /** RN04: la categoría corresponde si coinciden el género y la edad cae en el rango. */
        public boolean corresponde(Genero generoCiclista, int edad) {
            return genero == generoCiclista && edadMin <= edad && edad <= edadMax;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Tanda(Long id, LocalTime horaLargada) {
    }
}
