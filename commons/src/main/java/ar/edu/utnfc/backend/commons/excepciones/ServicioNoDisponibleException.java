package ar.edu.utnfc.backend.commons.excepciones;

/** Se traduce a HTTP 503. Guarda la causa para que el motivo real del fallo quede en el log. */
public class ServicioNoDisponibleException extends RuntimeException {

    public ServicioNoDisponibleException(String mensaje) {
        super(mensaje);
    }

    public ServicioNoDisponibleException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
