package esibuy.tienda.dto;

import java.math.BigDecimal;

public record ProductoAdminResumenDto(
        String id,
        String nombre,
        BigDecimal precio,
        int stock,
        boolean disponible,
        String imagen,
        String vendedorId,
        String nombreVendedor,
        String emailVendedor,
        String estadoVendedor) {
}