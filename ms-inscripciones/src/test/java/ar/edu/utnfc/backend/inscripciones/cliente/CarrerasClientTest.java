package ar.edu.utnfc.backend.inscripciones.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.edu.utnfc.backend.commons.excepciones.RecursoNoEncontradoException;
import ar.edu.utnfc.backend.commons.excepciones.ServicioNoDisponibleException;
import ar.edu.utnfc.backend.inscripciones.entity.Genero;
import java.net.SocketTimeoutException;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Simula las respuestas de ms-carreras: no hace llamadas reales. */
class CarrerasClientTest {

    private MockRestServiceServer msCarreras;
    private CarrerasClient cliente;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://ms-carreras");
        msCarreras = MockRestServiceServer.bindTo(builder).build();
        cliente = new CarrerasClient(builder.build());
    }

    @Test
    void leeLaCarreraYSusCategorias() {
        msCarreras.expect(requestTo("http://ms-carreras/api/carreras/3")).andRespond(withSuccess("""
                {"id":3,"nombre":"Gran Fondo","fecha":"2026-12-14","precio":25000.00,"tiempoLimiteMin":240,
                 "estado":"PUBLICADA","circuitoId":1,"distanciaKm":5.366,"categorias":["Elite / Sub23"]}
                """, MediaType.APPLICATION_JSON));
        msCarreras.expect(requestTo("http://ms-carreras/api/carreras/3/categorias")).andRespond(withSuccess("""
                [{"id":303,"carreraId":3,"tandaId":3,"nombre":"Elite / Sub23","genero":"M","edadMin":19,
                  "edadMax":29,"dorsalDesde":1,"dorsalHasta":99}]
                """, MediaType.APPLICATION_JSON));

        CarrerasClient.Carrera carrera = cliente.carrera(3L);
        CarrerasClient.Categoria categoria = cliente.categorias(3L).getFirst();

        assertThat(carrera.publicada()).isTrue();
        assertThat(carrera.fecha()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(categoria.corresponde(Genero.M, 25)).isTrue();
        assertThat(categoria.corresponde(Genero.M, 30)).isFalse();
        assertThat(categoria.corresponde(Genero.F, 25)).isFalse();
    }

    @Test
    void carreraInexistenteEs404() {
        msCarreras.expect(requestTo("http://ms-carreras/api/carreras/99")).andRespond(withResourceNotFound());

        assertThatThrownBy(() -> cliente.carrera(99L)).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void siMsCarrerasNoRespondeATiempoEs503() {
        msCarreras.expect(requestTo("http://ms-carreras/api/carreras/3"))
                .andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> cliente.carrera(3L)).isInstanceOf(ServicioNoDisponibleException.class);
    }

    @Test
    void siMsCarrerasFallaEs503() {
        msCarreras.expect(requestTo("http://ms-carreras/api/carreras/3/tandas")).andRespond(withServerError());

        assertThatThrownBy(() -> cliente.tandas(3L)).isInstanceOf(ServicioNoDisponibleException.class);
    }
}
