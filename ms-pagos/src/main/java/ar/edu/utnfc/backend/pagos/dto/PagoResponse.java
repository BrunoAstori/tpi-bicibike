package ar.edu.utnfc.backend.pagos.dto;

import ar.edu.utnfc.backend.pagos.entity.EstadoPago;
import ar.edu.utnfc.backend.pagos.entity.Pago;
import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PagoResponse(
        Long id,
        Long inscripcionId,
        BigDecimal monto,
        EstadoPago estado,
        String linkPago,
        String mpPaymentId,
        OffsetDateTime fechaCreacion,
        OffsetDateTime fechaActualizacion,
        boolean paraReembolso) {

    public static PagoResponse desde(Pago p) {
        return new PagoResponse(p.getId(), p.getInscripcionId(), p.getMonto(), p.getEstado(), p.getLinkPago(),
                p.getMpPaymentId(), p.getFechaCreacion(), p.getFechaActualizacion(), p.isParaReembolso());
    }
}
