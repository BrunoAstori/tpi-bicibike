package ar.edu.utnfc.backend.resultados.cliente;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/** Token de servicio de ms-resultados (client credentials, rol SERVICIO) para llamar a endpoints internos. */
@Component
public class TokenServicioClient {

    private final RestClient keycloakRestClient;
    private final String clientId;
    private final String clientSecret;

    public TokenServicioClient(RestClient keycloakRestClient, @Value("${keycloak.client-id}") String clientId,
            @Value("${keycloak.client-secret}") String clientSecret) {
        this.keycloakRestClient = keycloakRestClient;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
    }

    // shortcut: pide un token nuevo en cada uso, sin cache; alcanza porque solo se usa al abrir un cronometraje.
    public String token() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", clientId);
        form.add("client_secret", clientSecret);
        Map<?, ?> respuesta = keycloakRestClient.post().contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(Map.class);
        return "Bearer " + respuesta.get("access_token");
    }
}
