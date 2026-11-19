package ar.edu.utnfc.backend.resultados.cliente;

import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Endpoints internos de ms-inscripciones (rol SERVICIO). El record es una copia local: no se comparten DTOs. */
@Component
public class InscripcionesClient {

    private final RestClient inscripcionesRestClient;
    private final TokenServicioClient tokenServicio;

    public InscripcionesClient(RestClient inscripcionesRestClient, TokenServicioClient tokenServicio) {
        this.inscripcionesRestClient = inscripcionesRestClient;
        this.tokenServicio = tokenServicio;
    }

    /** Padrón: inscriptos CONFIRMADOS de la carrera. */
    public List<Inscripto> padron(Long carreraId) {
        return consultar("/api/inscripciones/padron?carreraId={id}", carreraId);
    }

    /** RN11: inscripciones CONFIRMADAS del ciclista en carreras de esa fecha. */
    public List<Inscripto> confirmadas(Long ciclistaId, LocalDate fecha) {
        return consultar("/api/inscripciones/confirmada?ciclistaId={id}&fecha={fecha}", ciclistaId, fecha);
    }

    private List<Inscripto> consultar(String uri, Object... parametros) {
        try {
            return inscripcionesRestClient.get().uri(uri, parametros)
                    .header(HttpHeaders.AUTHORIZATION, tokenServicio.token())
                    .retrieve().body(new ParameterizedTypeReference<>() { });
        } catch (RestClientException ex) {
            throw new ServicioNoDisponibleException("ms-inscripciones o Keycloak no responden; intente más tarde", ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Inscripto(Long inscripcionId, Long ciclistaId, String keycloakId, String nombre, Long carreraId, LocalDate fechaCarrera,
            int dorsal, Long categoriaId, String categoriaNombre, OffsetDateTime largada) {
    }
}
