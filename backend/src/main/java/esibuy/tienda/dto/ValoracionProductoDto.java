package esibuy.tienda.dto;

/**
 * Lo que necesita el detalle del producto para pintar las estrellas: el resumen del producto y si el
 * cliente que consulta puede valorar. Si no puede, "motivo" explica por qué; si ya valoró,
 * "miPuntuacion" trae su puntuación.
 */
public record ValoracionProductoDto(
        Double media,
        long numeroValoraciones,
        boolean puedeValorar,
        Integer miPuntuacion,
        String motivo) {
}
