package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProductoDetalleDto(
        String id,
        String nombre,
        String descripcion,
        BigDecimal precio,
        String imagen,
        List<String> categorias,
        boolean pocoStock,
        boolean requierePremium) {

    public ProductoDetalleDto(
            String id,
            String nombre,
            String descripcion,
            BigDecimal precio,
            String imagen,
            List<String> categorias,
            boolean pocoStock) {
        this(id, nombre, descripcion, precio, imagen, categorias, pocoStock, false);
    }
}
