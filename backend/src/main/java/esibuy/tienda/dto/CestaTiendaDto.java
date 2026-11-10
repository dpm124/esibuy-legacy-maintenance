package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Qué: Cesta de un cliente en una tienda concreta (HU-39).
 * Para qué: Permitir comprar tienda a tienda, porque un pedido solo lleva productos de un vendedor.
 * Cómo: Lleva el id del pedido EN_PROCESO (la cesta), el nombre comercial, sus líneas, el total y los artículos.
 */
public record CestaTiendaDto(
        String pedidoId,
        String vendedorId,
        String nombreTienda,
        List<LineaPedidoDto> lineas,
        BigDecimal total,
        int numeroArticulos) {
}