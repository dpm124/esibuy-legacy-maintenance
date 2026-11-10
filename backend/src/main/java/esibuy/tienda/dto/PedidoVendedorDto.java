package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Qué: Pedido tal y como lo ve el vendedor (HU-43 y HU-46).
 * Para qué: Que prepare el envío sin acceder a datos que no necesita, como el método de pago del cliente.
 * Cómo: Incluye productos, total, dirección en texto y las fechas de pago y de finalización.
 */
public record PedidoVendedorDto(
        String id,
        Instant fechaPago,
        Instant fechaFinalizacion,
        List<LineaPedidoDto> lineas,
        BigDecimal total,
        String direccionEnvio) {
}