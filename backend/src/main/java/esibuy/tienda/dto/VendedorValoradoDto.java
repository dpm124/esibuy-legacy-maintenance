package esibuy.tienda.dto;

/**
 * Qué: Vendedor ordenado por la nota media de sus productos.
 * Para qué: Mostrar el ranking global de vendedores mejor valorados a administración (HU 45.3).
 * Cómo: Incluye la identidad comercial y el resumen de sus valoraciones.
 */
public record VendedorValoradoDto(String id, String nombreComercial, double media, long total) {
}
