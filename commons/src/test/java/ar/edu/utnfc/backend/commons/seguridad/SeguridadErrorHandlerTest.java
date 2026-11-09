package ar.edu.utnfc.backend.commons.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SeguridadErrorHandlerTest {

    private final JsonMapper jsonMapper = JsonMapper.builder().build();
    private final SeguridadErrorHandler handler = new SeguridadErrorHandler(jsonMapper);
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/inscripciones");
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @Test
    void sinAutenticacionEscribe401ConElFormatoEstandar() throws Exception {
        handler.commence(request, response, new BadCredentialsException("detalle interno"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        assertThat(response.getContentType()).startsWith("application/json");
        JsonNode cuerpo = cuerpo();
        assertThat(cuerpo.get("timestamp").asString()).isNotBlank();
        assertThat(cuerpo.get("status").asInt()).isEqualTo(401);
        assertThat(cuerpo.get("codigo").asString()).isEqualTo("NO_AUTENTICADO");
        assertThat(cuerpo.get("mensaje").asString()).isEqualTo("Se requiere un token válido");
        assertThat(cuerpo.get("path").asString()).isEqualTo("/api/inscripciones");
        assertThat(cuerpo.get("errores").isEmpty()).isTrue();
    }

    @Test
    void sinPermisoEscribe403ConElFormatoEstandar() throws Exception {
        handler.handle(request, response, new AccessDeniedException("detalle interno"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).startsWith("application/json");
        JsonNode cuerpo = cuerpo();
        assertThat(cuerpo.get("status").asInt()).isEqualTo(403);
        assertThat(cuerpo.get("codigo").asString()).isEqualTo("ACCESO_DENEGADO");
        assertThat(cuerpo.get("mensaje").asString()).isEqualTo("No tiene permiso para realizar esta operación");
        assertThat(cuerpo.get("path").asString()).isEqualTo("/api/inscripciones");
    }

    private JsonNode cuerpo() {
        return jsonMapper.readTree(response.getContentAsByteArray());
    }
}
