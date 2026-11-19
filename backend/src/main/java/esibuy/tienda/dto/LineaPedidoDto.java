package esibuy.tienda.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Qué: Línea de un pedido o de una cesta tal y como la ve el frontend (HU-39 a HU-46).
 * Para qué: Usar un único formato para la cesta, el pedido y las pantallas del vendedor.
 * Cómo: Copia los datos y calcula el subtotal; el stock solo se incluye en la cesta y yaValorado
 * solo en pedidos finalizados.
 */
public record LineaPedidoDto(
        String productoId,
        String nombre,
        String imagen,
        BigDecimal precioUnitario,
        BigDecimal descuentoAplicado,
        int cantidad,
        @JsonInclude(JsonInclude.Include.NON_NULL) Integer stockDisponible,
        BigDecimal subtotal,
        @JsonInclude(JsonInclude.Include.NON_NULL) Boolean yaValorado) {
}