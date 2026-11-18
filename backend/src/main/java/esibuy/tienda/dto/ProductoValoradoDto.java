package esibuy.tienda.dto;

/**
 * Qué: Producto de un vendedor con su valoración media y el número de valoraciones recibidas.
 * Para qué: Componer los rankings de mejor y peor valorados del vendedor (PBI 286).
 * Cómo: Record de solo lectura que rellena ValoracionVendedorService; solo existe para productos con
 *     al menos una valoración.
 */
public record ProductoValoradoDto(String id, String nombre, String imagen, double media, long total) {
}