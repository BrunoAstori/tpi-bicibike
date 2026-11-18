package ar.edu.utnfc.backend.pagos.entity;

/** Estados del pago (docs/02, "Estados y transiciones"). REEMBOLSADO no está: el reembolso (F10) no se implementa. */
public enum EstadoPago {
    PENDIENTE,
    APROBADO,
    RECHAZADO
}
