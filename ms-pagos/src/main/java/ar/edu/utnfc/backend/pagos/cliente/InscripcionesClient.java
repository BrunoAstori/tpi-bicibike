package ar.edu.utnfc.backend.pagos.cliente;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Llamadas a ms-inscripciones. Los records son copias locales de lo que se usa: no se comparten DTOs entre servicios.
 */
@Component
public class InscripcionesClient {

    private final RestClient inscripcionesRestClient;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;

    public InscripcionesClient(RestClient inscripcionesRestClient,
            @Value("${keycloak.token-url}") String tokenUrl,
            @Value("${keycloak.client-id}") String clientId,
            @Value("${keycloak.client-secret}") String clientSecret) {
        this.inscripcionesRestClient = inscripcionesRestClient;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    /**
     * F06: la inscripción, pedida con el token del propio ciclista. Así ms-inscripciones aplica su control de
     * propiedad (RN20): si es de otro ciclista responde 403 y acá se devuelve 403.
     */
    public Inscripcion inscripcion(Long id, String tokenCiclista) {
        try {
            return inscripcionesRestClient.get().uri("/api/inscripciones/{id}", id)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenCiclista)
                    .retrieve().body(Inscripcion.class);
        } catch (HttpClientErrorException.NotFound ex) {
            throw new RecursoNoEncontradoException("No existe la inscripción " + id);
        } catch (HttpClientErrorException.Forbidden ex) {
            throw new AccessDeniedException("La inscripción " + id + " es de otro ciclista");
        } catch (RestClientException ex) {
            throw new ServicioNoDisponibleException("ms-inscripciones no responde; intente más tarde", ex);
        }
    }

    /**
     * F07: confirma la inscripción por pago aprobado, con el token de servicio de ms-pagos (rol SERVICIO).
     * Idempotente del lado de ms-inscripciones. RN08: si ya no estaba PENDIENTE_PAGO responde 409 → ConflictoException.
     */
    public void confirmar(Long inscripcionId) {
        try {
            inscripcionesRestClient.patch().uri("/api/inscripciones/{id}/confirmacion", inscripcionId)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenDeServicio())
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict ex) {
            throw new ConflictoException("La inscripción " + inscripcionId + " ya no está pendiente de pago");
        } catch (RestClientException ex) {
            throw new ServicioNoDisponibleException("ms-inscripciones o Keycloak no responden", ex);
        }
    }

    // shortcut: pide un token nuevo en cada aviso, sin cache; alcanza porque los avisos son pocos.
    private String tokenDeServicio() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        Map<?, ?> respuesta = inscripcionesRestClient.post().uri(tokenUrl)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(Map.class);
        return (String) respuesta.get("access_token");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Inscripcion(Long id, Long carreraId, String categoriaNombre, int dorsal, BigDecimal precio,
            String estado) {

        public boolean pendienteDePago() {
            return "PENDIENTE_PAGO".equals(estado);
        }
    }
}
