package ar.edu.utnfc.backend.inscripciones.entity;

import static ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion.CANCELADA;
import static ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion.CONFIRMADA;
import static ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion.PENDIENTE_PAGO;
import static ar.edu.utnfc.backend.inscripciones.entity.EstadoInscripcion.VENCIDA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ar.edu.utnfc.backend.commons.excepciones.ConflictoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** D19: todas las transiciones del patrón State, válidas e inválidas (tabla de docs/02, "Inscripción"). */
class EstadoInscripcionTest {

    @Test
    void pendientePagoSeConfirmaVenceOCancela() {
        assertThat(PENDIENTE_PAGO.confirmar()).isEqualTo(CONFIRMADA);
        assertThat(PENDIENTE_PAGO.vencer()).isEqualTo(VENCIDA);
        assertThat(PENDIENTE_PAGO.cancelar()).isEqualTo(CANCELADA);
    }

    @Test
    void confirmadaSeCancela() {
        assertThat(CONFIRMADA.cancelar()).isEqualTo(CANCELADA);
    }

    @Test
    void confirmarUnaConfirmadaNoCambiaNada() {
        assertThat(CONFIRMADA.confirmar()).isEqualTo(CONFIRMADA);
    }

    @Test
    void unaConfirmadaNoVence() {
        assertThatThrownBy(CONFIRMADA::vencer).isInstanceOf(ConflictoException.class);
    }

    @ParameterizedTest
    @EnumSource(names = {"VENCIDA", "CANCELADA"})
    void losEstadosFinalesNoAdmitenNingunaAccion(EstadoInscripcion estado) {
        assertThatThrownBy(estado::confirmar).isInstanceOf(ConflictoException.class)
                .hasMessageContaining(estado.name());
        assertThatThrownBy(estado::vencer).isInstanceOf(ConflictoException.class);
        assertThatThrownBy(estado::cancelar).isInstanceOf(ConflictoException.class);
    }

    @Test
    void soloLaConfirmadaEstaPagada() {
        assertThat(CONFIRMADA.pagada()).isTrue();
        assertThat(PENDIENTE_PAGO.pagada()).isFalse();
        assertThat(VENCIDA.pagada()).isFalse();
        assertThat(CANCELADA.pagada()).isFalse();
    }
}
