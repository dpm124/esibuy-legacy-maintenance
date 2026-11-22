package esibuy.tienda.dto;

import java.math.BigDecimal;

/**
 * Qué: Información estadística de un producto de la tienda.
 * Para qué: Mostrar al vendedor las unidades vendidas y el importe generado.
 * Cómo: Incluye los datos identificativos del producto y sus resultados de ventas.
 */

public record EstadisticaProductoDto(
    String productoId,
    String nombre,
    String imagen,
    int unidadesVendidas,
    BigDecimal importeTotal) {
}
