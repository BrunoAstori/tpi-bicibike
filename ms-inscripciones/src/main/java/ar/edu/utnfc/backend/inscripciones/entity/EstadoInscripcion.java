package ar.edu.utnfc.backend.inscripciones.entity;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import java.util.List;

/**
 * Patrón State (D19): cada estado sabe a qué estado pasa con cada acción.
 * Por defecto una acción no está permitida (409); cada estado redefine solo las que admite.
 * Tabla de transiciones: docs/02-alcance-mvp.md, "Estados y transiciones".
 */
public enum EstadoInscripcion {

    PENDIENTE_PAGO {
        @Override
        public EstadoInscripcion confirmar() {
            return CONFIRMADA;      // RN08: pago aprobado
        }

        @Override
        public EstadoInscripcion vencer() {
            return VENCIDA;         // RN06: 48 h sin pago o cierre de inscripciones
        }

        @Override
        public EstadoInscripcion cancelar() {
            return CANCELADA;       // RN09
        }
    },

    CONFIRMADA {
        @Override
        public EstadoInscripcion confirmar() {
            return CONFIRMADA;      // RN08: un aviso de pago repetido no cambia nada (idempotente)
        }

        @Override
        public EstadoInscripcion cancelar() {
            return CANCELADA;       // RN09
        }

        @Override
        public boolean pagada() {
            return true;
        }
    },

    // Estados finales: no admiten ninguna acción. RN08: un pago sobre una VENCIDA o CANCELADA no la reactiva.
    VENCIDA,
    CANCELADA;

    /** RN03 y RN05: estados que ocupan el lugar del ciclista y el dorsal en la carrera. */
    public static final List<EstadoInscripcion> ACTIVOS = List.of(PENDIENTE_PAGO, CONFIRMADA);

    public EstadoInscripcion confirmar() {
        throw noPermitida("confirmar");
    }

    public EstadoInscripcion vencer() {
        throw noPermitida("vencer");
    }

    public EstadoInscripcion cancelar() {
        throw noPermitida("cancelar");
    }

    /** RN09: solo una inscripción pagada puede tener reembolso. */
    public boolean pagada() {
        return false;
    }

    private ConflictoException noPermitida(String accion) {
        return new ConflictoException("No se puede " + accion + " una inscripción en estado " + name());
    }
}
