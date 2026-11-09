package ar.edu.utnfc.backend.commons.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ReglaDeNegocioException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    record Datos(@NotBlank(message = "es obligatorio") String nombre) {
    }

    /** Las excepciones de dominio de los servicios extienden las de commons. */
    static class InscripcionDuplicadaException extends ConflictoException {
        InscripcionDuplicadaException() {
            super("Inscripción duplicada");
        }
    }

    @RestController
    static class ControladorDePrueba {
        @GetMapping("/no-encontrado")
        void noEncontrado() {
            throw new RecursoNoEncontradoException("mensaje del dominio");
        }

        @GetMapping("/conflicto")
        void conflicto() {
            throw new ConflictoException("mensaje del dominio");
        }

        @GetMapping("/regla")
        void regla() {
            throw new ReglaDeNegocioException("mensaje del dominio");
        }

        @GetMapping("/no-disponible")
        void noDisponible() {
            throw new ServicioNoDisponibleException("mensaje del dominio", new RuntimeException("timeout"));
        }

        @GetMapping("/externo")
        void externo() {
            throw new ServicioExternoException("mensaje del dominio");
        }

        @GetMapping("/roto")
        void roto() {
            throw new IllegalStateException("detalle secreto");
        }

        @GetMapping("/duplicada")
        void duplicada() {
            throw new InscripcionDuplicadaException();
        }

        @PostMapping("/cuerpo")
        void cuerpo(@Valid @RequestBody Datos datos) {
        }

        @GetMapping("/parametro")
        void parametro(@RequestParam @Min(value = 1, message = "debe ser positiva") int edad) {
        }

        @GetMapping("/carreras/{id}")
        void carrera(@PathVariable long id) {
        }

        @GetMapping("/prohibido")
        void prohibido() {
            throw new AccessDeniedException("detalle interno");
        }
    }

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ControladorDePrueba())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @AfterEach
    void limpiarSeguridad() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @CsvSource({
            "/no-encontrado, 404, RECURSO_NO_ENCONTRADO",
            "/conflicto, 409, CONFLICTO",
            "/regla, 422, REGLA_DE_NEGOCIO",
            "/no-disponible, 503, SERVICIO_NO_DISPONIBLE",
            "/externo, 502, SERVICIO_EXTERNO"
    })
    void traduceLasExcepcionesBaseAlFormatoEstandar(String ruta, int status, String codigo) throws Exception {
        mockMvc.perform(get(ruta))
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.timestamp").isNotEmpty())
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andExpect(jsonPath("$.mensaje").value("mensaje del dominio"))
                .andExpect(jsonPath("$.path").value(ruta))
                .andExpect(jsonPath("$.errores").isEmpty());
    }

    @Test
    void unaExcepcionDeDominioSeTraduceComoSuClaseBase() throws Exception {
        mockMvc.perform(get("/duplicada"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLICTO"))
                .andExpect(jsonPath("$.mensaje").value("Inscripción duplicada"));
    }

    @Test
    void unCuerpoInvalidoDevuelve400ConErroresPorCampo() throws Exception {
        mockMvc.perform(post("/cuerpo").contentType(MediaType.APPLICATION_JSON).content("{\"nombre\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.nombre").value("es obligatorio"));
    }

    @Test
    void unParametroInvalidoDevuelve400ConErroresPorCampo() throws Exception {
        mockMvc.perform(get("/parametro").param("edad", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.edad").value("debe ser positiva"));
    }

    @Test
    void unValorDeTipoIncorrectoDevuelve400() throws Exception {
        mockMvc.perform(get("/carreras/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACION"))
                .andExpect(jsonPath("$.errores.id").isNotEmpty());
    }

    @Test
    void unJsonMalFormadoDevuelve400() throws Exception {
        mockMvc.perform(post("/cuerpo").contentType(MediaType.APPLICATION_JSON).content("{ no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("JSON_INVALIDO"));
    }

    @Test
    void unUsuarioAutenticadoSinPermisoRecibe403SinDetallesInternos() throws Exception {
        autenticarCon(new TestingAuthenticationToken("ciclista1", "n/a", "ROLE_CICLISTA"));

        mockMvc.perform(get("/prohibido"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACCESO_DENEGADO"))
                .andExpect(jsonPath("$.mensaje").value("No tiene permiso para realizar esta operación"));
    }

    @Test
    void sinTokenNoRespondeElHandlerParaQueSpringSecurityDevuelva401() {
        autenticarCon(new AnonymousAuthenticationToken("clave", "anonimo",
                AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThatThrownBy(() -> mockMvc.perform(get("/prohibido")))
                .hasCauseInstanceOf(AccessDeniedException.class);
    }

    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void unErrorInesperadoDevuelve500GenericoYDejaElDetalleEnElLog(CapturedOutput log) throws Exception {
        String cuerpo = mockMvc.perform(get("/roto"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.mensaje").value("Ocurrió un error inesperado"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(cuerpo).doesNotContain("secreto", "IllegalStateException", "GlobalExceptionHandlerTest");
        assertThat(log).contains("IllegalStateException", "detalle secreto");
    }

    @Test
    void unErrorPropioDeSpringConservaSuStatus() throws Exception {
        mockMvc.perform(post("/no-encontrado"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.codigo").value("METHOD_NOT_ALLOWED"))
                .andExpect(jsonPath("$.path").value("/no-encontrado"));
    }

    private void autenticarCon(Authentication autenticacion) {
        SecurityContextHolder.getContext().setAuthentication(autenticacion);
    }
}
