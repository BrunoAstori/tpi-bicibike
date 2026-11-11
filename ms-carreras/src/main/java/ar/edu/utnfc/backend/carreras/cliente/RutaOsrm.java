package ar.edu.utnfc.backend.carreras.cliente;

/** Lo que el sistema usa de la respuesta de OSRM: la distancia y el trazado (polyline). */
public record RutaOsrm(double distanciaMetros, String trazado) {
}
