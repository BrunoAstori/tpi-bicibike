package ar.edu.utnfc.backend.commons.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

class KeycloakRolesConverterTest {

    private final KeycloakRolesConverter converter = new KeycloakRolesConverter();

    @Test
    void convierteLosRolesDelRealmEnAutoridadesConPrefijo() {
        Jwt jwt = token().claim("realm_access", Map.of("roles", List.of(Roles.CICLISTA, Roles.ADMIN))).build();

        assertThat(converter.convert(jwt))
                .extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_CICLISTA", "ROLE_ADMIN");
    }

    @Test
    void sinClaimRealmAccessNoDaAutoridades() {
        assertThat(converter.convert(token().build())).isEmpty();
    }

    @Test
    void conRealmAccessSinRolesNoDaAutoridades() {
        Jwt jwt = token().claim("realm_access", Map.of("otro", "valor")).build();

        assertThat(converter.convert(jwt)).isEmpty();
    }

    private Jwt.Builder token() {
        return Jwt.withTokenValue("token").header("alg", "RS256").subject("id-del-usuario");
    }
}
