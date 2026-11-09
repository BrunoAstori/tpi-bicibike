package ar.edu.utnfc.backend.commons.excepciones;

/** Se traduce a HTTP 502: falló una API externa, como OSRM o Mercado Pago. Guarda la causa para el log. */
public class ServicioExternoException extends RuntimeException {

    public ServicioExternoException(String mensaje) {
        super(mensaje);
    }

    public ServicioExternoException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
