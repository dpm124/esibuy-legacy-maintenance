package esibuy.tienda.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Qué: Pedido tal y como lo ve el cliente (HU-40, HU-41, HU-42, HU-44 y HU-45).
 * Para qué: Mostrar su estado, productos, entrega, pago y las fechas de cierre en "Mis pedidos" y en el pago.
 * Cómo: Copia los datos del pedido; el logo del método de pago solo se rellena al consultar un pedido concreto.
 */
public record PedidoRespuestaDto(
        String id,
        String estado,
        List<LineaPedidoDto> lineas,
        BigDecimal total,
        Map<String, Object> direccionEnvio,
        String metodoPago,
        Instant fechaCreacion,
        Instant fechaFinalizacion,
        Instant fechaCancelacion,
        @JsonInclude(JsonInclude.Include.NON_NULL) String logoMetodoPago) {
}