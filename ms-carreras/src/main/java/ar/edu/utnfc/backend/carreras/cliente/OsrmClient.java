package ar.edu.utnfc.backend.carreras.cliente;

import ar.edu.utnfc.backend.carreras.dto.PuntoRequest;
import ar.edu.utnfc.backend.commons.excepciones.ServicioExternoException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Cliente de la API pública de OSRM (servicio route). Documentación: https://project-osrm.org/docs/v5.24.0/api/
 * Ejemplo: GET /route/v1/driving/-64.18,-31.42;-64.17,-31.43?overview=full&geometries=polyline
 */
@Component
public class OsrmClient {

    private final RestClient osrmRestClient;
    private final double distanciaMaximaACalleMetros;

    public OsrmClient(RestClient osrmRestClient,
            @Value("${osrm.distancia-maxima-a-calle-metros}") double distanciaMaximaACalleMetros) {
        this.osrmRestClient = osrmRestClient;
        this.distanciaMaximaACalleMetros = distanciaMaximaACalleMetros;
    }

    /** RN10: traza el recorrido que pasa por los puntos, en orden. Si OSRM falla, ServicioExternoException (502). */
    public RutaOsrm trazar(List<PuntoRequest> puntos) {
        // OSRM pide las coordenadas como longitud,latitud (al revés de lo habitual), separadas por ";".
        String coordenadas = puntos.stream()
                .map(p -> String.format(Locale.ROOT, "%.6f,%.6f", p.longitud(), p.latitud()))
                .collect(Collectors.joining(";"));

        RespuestaOsrm respuesta;
        try {
            respuesta = osrmRestClient.get()
                    .uri("/route/v1/driving/" + coordenadas + "?overview=full&geometries=polyline")
                    .retrieve()
                    .body(RespuestaOsrm.class);
        } catch (RestClientException ex) {
            // Timeout, sin conexión o error HTTP de OSRM (por ejemplo 400 con code=NoRoute).
            throw new ServicioExternoException("OSRM no respondió o no pudo trazar el circuito", ex);
        }

        if (respuesta == null || !"Ok".equals(respuesta.code()) || respuesta.routes() == null
                || respuesta.routes().isEmpty() || respuesta.waypoints() == null) {
            throw new ServicioExternoException("OSRM no encontró una ruta entre los puntos");
        }
        // OSRM siempre "pega" cada punto a la calle más cercana, aunque esté a kilómetros (un punto en el mar).
        // Si tuvo que moverlo demasiado, el punto no está sobre una calle y no hay ruta real.
        for (int i = 0; i < respuesta.waypoints().size(); i++) {
            if (respuesta.waypoints().get(i).distance() > distanciaMaximaACalleMetros) {
                throw new ServicioExternoException("OSRM no encontró una calle cerca del punto " + (i + 1));
            }
        }
        Ruta ruta = respuesta.routes().getFirst();
        return new RutaOsrm(ruta.distance(), ruta.geometry());
    }

    // Solo los campos de la respuesta de OSRM que se usan.
    @JsonIgnoreProperties(ignoreUnknown = true)
    record RespuestaOsrm(String code, List<Ruta> routes, List<Waypoint> waypoints) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Ruta(double distance, String geometry) {
    }

    /** {@code distance}: metros entre el punto pedido y el punto de la calle donde OSRM lo ubicó. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record Waypoint(double distance) {
    }
}
