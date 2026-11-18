package esibuy.tienda.dto;

import java.util.List;

/**
 * Qué: Valoraciones de la tienda de un vendedor: su nota media y los productos mejor y peor valorados.
 * Para qué: Que el vendedor conozca la opinión de los clientes sobre sus productos (PBI 286).
 * Cómo: Record de solo lectura. La nota media es null y el total 0 si ningún producto ha sido valorado.
 */
public record ValoracionesVendedorDto(
        Double notaMedia,
        long totalValoraciones,
        List<ProductoValoradoDto> mejorValorados,
        List<ProductoValoradoDto> peorValorados) {
}
