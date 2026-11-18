package ar.edu.utnfc.backend.resultados.dto;

/**
 * Una fila de la tabla de posiciones. Para DNF y tiempos sin resolver: posición, tiempo y diferencias vacíos.
 * condicion: CLASIFICADO, EN_REVISION, EN_CARRERA o DNF.
 */
public record FilaClasificacion(
        Integer posicion,
        int dorsal,
        Long ciclistaId,
        String nombre,
        Long tiempoTotalSeg,
        String tiempoTotal,
        Long difAnteriorSeg,
        Long difPrimeroSeg,
        String condicion) {

    /** Segundos a "h:mm:ss" (vacío si no hay tiempo). */
    public static String formato(Long segundos) {
        if (segundos == null) {
            return null;
        }
        return String.format("%d:%02d:%02d", segundos / 3600, segundos % 3600 / 60, segundos % 60);
    }
}
