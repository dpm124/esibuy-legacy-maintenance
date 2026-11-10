package esibuy.tienda.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Qué: Una opción elegible de dirección o de método de pago (HU-40).
 * Para qué: Mostrar un texto legible y, en los métodos de pago, el logo de su tipo.
 * Cómo: Id y descripción; el logo solo viaja cuando existe, por eso las direcciones no lo llevan.
 */
public record OpcionPedidoDto(
        String id,
        String descripcion,
        @JsonInclude(JsonInclude.Include.NON_NULL) String logo) {
}