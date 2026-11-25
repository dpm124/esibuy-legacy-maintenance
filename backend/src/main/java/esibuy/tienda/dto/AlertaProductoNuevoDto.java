package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.time.Instant;

import esibuy.tienda.model.TipoAlerta;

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
        boolean leida,
        TipoAlerta tipo,
        BigDecimal precioAnterior,
        BigDecimal precioNuevo) {

    /** Constructor de compatibilidad para alertas de producto nuevo. */
    public AlertaProductoNuevoDto(String id, String productoId, String nombreProducto, String categoria,
            Instant fecha, boolean leida) {
        this(id, productoId, nombreProducto, categoria, fecha, leida, TipoAlerta.PRODUCTO_NUEVO, null, null);
    }
}
