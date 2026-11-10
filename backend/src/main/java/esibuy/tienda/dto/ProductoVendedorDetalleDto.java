package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record ProductoVendedorDetalleDto(
        String id,
        String nombre,
        String descripcion,
        BigDecimal precio,
        String imagen,
        List<String> categorias,
        List<String> idsCategorias,
        int stock,
        boolean disponible,
        boolean soloPremium,
        BigDecimal descuento,
        BigDecimal descuentoPremium,
        Instant fechaCreacion) {
}
