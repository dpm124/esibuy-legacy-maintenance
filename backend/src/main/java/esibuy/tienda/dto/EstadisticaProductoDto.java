package esibuy.tienda.dto;

/**
 * Qué: Información estadística de un producto de la tienda.
 * Para qué: Mostrar al vendedor las unidades vendidas y el importe generado.
 * Cómo: Incluye los datos identificativos del producto y sus resultados de ventas; el importe se expresa
 * en céntimos enteros.
 */

public record EstadisticaProductoDto(
    String productoId,
    String nombre,
    String imagen,
    int unidadesVendidas,
    long importeTotalCentimos) {
}
