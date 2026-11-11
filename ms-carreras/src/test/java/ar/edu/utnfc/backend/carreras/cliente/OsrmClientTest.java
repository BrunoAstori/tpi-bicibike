package ar.edu.utnfc.backend.carreras.cliente;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ar.edu.utnfc.backend.carreras.dto.PuntoRequest;
import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import java.net.SocketTimeoutException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/** Simula las respuestas de OSRM: no hace llamadas reales. */
class OsrmClientTest {

    private static final String URL_ESPERADA =
            "http://osrm/route/v1/driving/-64.187623,-31.428116;-64.179404,-31.432679?overview=full&geometries=polyline";

    private final List<PuntoRequest> puntos = List.of(
            new PuntoRequest(-31.428116, -64.187623),
            new PuntoRequest(-31.432679, -64.179404));

    private MockRestServiceServer osrm;
    private OsrmClient cliente;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://osrm");
        osrm = MockRestServiceServer.bindTo(builder).build();
        cliente = new OsrmClient(builder.build(), 100);
    }

    @Test
    void devuelveDistanciaYTrazadoYMandaLasCoordenadasComoLongitudLatitud() {
        osrm.expect(requestTo(URL_ESPERADA)).andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"code":"Ok",
                         "routes":[{"distance":5366.2,"duration":600,"geometry":"abc"}],
                         "waypoints":[{"distance":0.0,"name":"Buenos Aires"},{"distance":12.5,"name":"Lugones"}]}
                        """, MediaType.APPLICATION_JSON));

        RutaOsrm ruta = cliente.trazar(puntos);

        assertThat(ruta.distanciaMetros()).isEqualTo(5366.2);
        assertThat(ruta.trazado()).isEqualTo("abc");
        osrm.verify();
    }

    @Test
    void siOsrmRespondeErrorLanzaServicioExterno() {
        osrm.expect(requestTo(URL_ESPERADA))
                .andRespond(withBadRequest().body("{\"code\":\"NoRoute\"}").contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> cliente.trazar(puntos)).isInstanceOf(ServicioExternoException.class);
    }

    @Test
    void siOsrmNoRespondeATiempoLanzaServicioExterno() {
        osrm.expect(requestTo(URL_ESPERADA)).andRespond(withException(new SocketTimeoutException("Read timed out")));

        assertThatThrownBy(() -> cliente.trazar(puntos)).isInstanceOf(ServicioExternoException.class);
    }

    @Test
    void siOsrmNoEncuentraRutaLanzaServicioExterno() {
        osrm.expect(requestTo(URL_ESPERADA))
                .andRespond(withSuccess("{\"code\":\"NoRoute\",\"routes\":[]}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> cliente.trazar(puntos)).isInstanceOf(ServicioExternoException.class);
    }

    @Test
    void siUnPuntoQuedaLejosDeLaCalleLanzaServicioExterno() {
        // Un punto en el mar: OSRM lo "pega" a una calle a 1500 m y responde Ok igual.
        osrm.expect(requestTo(URL_ESPERADA)).andRespond(withSuccess("""
                {"code":"Ok",
                 "routes":[{"distance":9000,"geometry":"abc"}],
                 "waypoints":[{"distance":0.0},{"distance":1500.0}]}
                """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> cliente.trazar(puntos))
                .isInstanceOf(ServicioExternoException.class)
                .hasMessageContaining("punto 2");
    }
}
