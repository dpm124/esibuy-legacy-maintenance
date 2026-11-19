package esibuy.tienda.dto;

import java.time.Instant;

/**
 * Alerta de producto nuevo tal y como la ve el cliente (HDU 292): qué producto es, por qué categoría favorita
 * se le avisa, cuándo se generó y si ya la ha leído.
 */
public record AlertaProductoNuevoDto(
        String id,
        String productoId,
        String nombreProducto,
        String categoria,
        Instant fecha,
        boolean leida) {
}
