package ar.edu.utnfc.backend.commons.excepciones;

/** Se traduce a HTTP 422. */
public class ReglaDeNegocioException extends RuntimeException {

    public ReglaDeNegocioException(String mensaje) {
        super(mensaje);
    }
}
