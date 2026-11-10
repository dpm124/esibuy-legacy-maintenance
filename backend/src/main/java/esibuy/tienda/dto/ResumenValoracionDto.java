package esibuy.tienda.dto;

/** Media de estrellas (null si aún no hay valoraciones) y número de valoraciones de un producto. */
public record ResumenValoracionDto(Double media, long total) {
}
