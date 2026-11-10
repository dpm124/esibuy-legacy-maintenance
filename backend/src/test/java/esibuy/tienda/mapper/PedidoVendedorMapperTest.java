package esibuy.tienda.mapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.math.BigDecimal;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;

class PedidoVendedorMapperTest {

    private static final ObjectId ID_VENDEDOR = new ObjectId();

    @Test
    void laVistaDelVendedorMuestraLaDireccionEnTextoYNoElMetodoDePago() {
        Pedido pedido = crearPedido();
        pedido.establecerDatosEntrega(new Document("descripcion", "Calle Mayor, 1, 13001, Ciudad Real"),
                new MetodoPagoPedido(new ObjectId(), "Visa", "4242"));

        PedidoVendedorDto vista = PedidoVendedorMapper.aVistaDelVendedor(pedido);

        assertEquals("Calle Mayor, 1, 13001, Ciudad Real", vista.direccionEnvio());
        assertEquals(new BigDecimal("40.00"), vista.total());
        assertEquals(1, vista.lineas().size());
    }

    @Test
    void sinDireccionLaVistaDelVendedorNoLaIncluye() {
        assertNull(PedidoVendedorMapper.aVistaDelVendedor(crearPedido()).direccionEnvio());
    }

    private Pedido crearPedido() {
        Pedido pedido = Pedido.nuevaCesta(new ObjectId(), ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "id", new ObjectId());
        pedido.establecerLinea(new LineaPedido(new ObjectId(), ID_VENDEDOR, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, 2));

        return pedido;
    }
}