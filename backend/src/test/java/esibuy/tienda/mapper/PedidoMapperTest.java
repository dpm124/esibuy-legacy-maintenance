package esibuy.tienda.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import esibuy.tienda.dto.LineaPedidoDto;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;

class PedidoMapperTest {

    private static final ObjectId ID_VENDEDOR = new ObjectId();

    @Test
    void laRespuestaDescribeElMetodoDePagoYCopiaLosDatosDelPedido() {
        Pedido pedido = crearPedido();
        pedido.establecerDatosEntrega(new Document("descripcion", "Calle Mayor, 1"),
                new MetodoPagoPedido(new ObjectId(), "Visa", "4242"));

        PedidoRespuestaDto respuesta = PedidoMapper.aRespuesta(pedido);

        assertEquals("EN_PROCESO", respuesta.estado());
        assertEquals("Visa terminada en 4242", respuesta.metodoPago());
        assertEquals(new BigDecimal("40.00"), respuesta.total());
        assertNull(respuesta.logoMetodoPago());
    }

    @Test
    void sinMetodoDePagoLaRespuestaNoLoDescribe() {
        assertNull(PedidoMapper.aRespuesta(crearPedido()).metodoPago());
    }

    @Test
    void laRespuestaConLogoIncluyeElLogoRecibido() {
        PedidoRespuestaDto respuesta = PedidoMapper.aRespuestaConLogo(crearPedido(), "/imagenes/metodos-pago/visa.svg");

        assertEquals("/imagenes/metodos-pago/visa.svg", respuesta.logoMetodoPago());
    }

    @Test
    void laRespuestaIncluyeLasFechasDeCierreDeUnPedidoFinalizado() {
        Pedido pedido = crearPedido();
        ReflectionTestUtils.setField(pedido, "estado", EstadoPedido.FINALIZADO);
        ReflectionTestUtils.setField(pedido, "fechaFinalizacion", java.time.Instant.now());

        PedidoRespuestaDto respuesta = PedidoMapper.aRespuesta(pedido);

        assertNotNull(respuesta.fechaFinalizacion());
        assertNull(respuesta.fechaCancelacion());
    }

    @Test
    void laLineaIncluyeElSubtotalConDescuentoYElStockIndicado() {
        LineaPedido linea = new LineaPedido(new ObjectId(), ID_VENDEDOR, "Auriculares", null,
                new BigDecimal("49.99"), new BigDecimal("10"), 1);

        LineaPedidoDto dto = PedidoMapper.aLineaDto(linea, 7);

        assertEquals(new BigDecimal("44.99"), dto.subtotal());
        assertEquals(7, dto.stockDisponible());
    }

    private Pedido crearPedido() {
        Pedido pedido = Pedido.nuevaCesta(new ObjectId(), ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "id", new ObjectId());
        pedido.establecerLinea(new LineaPedido(new ObjectId(), ID_VENDEDOR, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, 2));

        return pedido;
    }
}