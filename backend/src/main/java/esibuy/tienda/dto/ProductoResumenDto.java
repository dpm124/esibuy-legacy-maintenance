package esibuy.tienda.dto;

import java.math.BigDecimal;

/**
 * Qué: Resumen de un producto para la tabla de "Mis productos" (HU-29).
 * Para qué: Que el vendedor vea de un vistazo nombre, precio, stock, estado e imagen.
 * Cómo: Record de solo lectura que rellena ProductoService a partir del documento del producto.
 */
public record ProductoResumenDto(
        String id,
        String nombre,
        BigDecimal precio,
        int stock,
        boolean disponible,
        String imagen
) {
}