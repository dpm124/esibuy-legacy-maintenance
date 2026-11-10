package esibuy.tienda.dto;

import java.util.List;

/**
 * Qué: Opciones de entrega y pago que tiene guardadas el cliente (HU-40).
 * Para qué: Rellenar los desplegables de "Detalles del pedido".
 * Cómo: Agrupa sus direcciones y sus métodos de pago como opciones de texto.
 */
public record OpcionesPedidoDto(List<OpcionPedidoDto> direcciones, List<OpcionPedidoDto> metodosPago) {
}