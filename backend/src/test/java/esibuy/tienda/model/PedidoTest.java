package esibuy.tienda.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.util.ReflectionTestUtils;

class PedidoTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PRODUCTO_A = new ObjectId();
    private static final ObjectId ID_PRODUCTO_B = new ObjectId();

    @Test
    void unaCestaNuevaEstaEnProcesoVaciaYConTotalCero() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);

        assertEquals(EstadoPedido.EN_PROCESO, cesta.getEstado());
        assertTrue(cesta.getLineas().isEmpty());
        assertEquals(new BigDecimal("0.00"), cesta.getTotal());
        assertTrue(cesta.esCesta());
    }

    @Test
    void establecerLineaSumaSuSubtotalAlTotal() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);

        cesta.establecerLinea(crearLinea(ID_PRODUCTO_A, "20.00", "0", 2));
        cesta.establecerLinea(crearLinea(ID_PRODUCTO_B, "49.99", "10", 1));

        assertEquals(2, cesta.getLineas().size());
        assertEquals(new BigDecimal("84.99"), cesta.getTotal());
    }

    @Test
    void establecerLineaDelMismoProductoLaSustituyeSinDuplicarla() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        cesta.establecerLinea(crearLinea(ID_PRODUCTO_A, "20.00", "0", 2));

        cesta.establecerLinea(crearLinea(ID_PRODUCTO_A, "20.00", "0", 5));

        assertEquals(1, cesta.getLineas().size());
        assertEquals(5, cesta.buscarLinea(ID_PRODUCTO_A).orElseThrow().getCantidad());
        assertEquals(new BigDecimal("100.00"), cesta.getTotal());
    }

    @Test
    void eliminarLineaRecalculaElTotal() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        cesta.establecerLinea(crearLinea(ID_PRODUCTO_A, "20.00", "0", 2));
        cesta.establecerLinea(crearLinea(ID_PRODUCTO_B, "10.00", "0", 1));

        cesta.eliminarLinea(ID_PRODUCTO_A);

        assertEquals(1, cesta.getLineas().size());
        assertEquals(new BigDecimal("10.00"), cesta.getTotal());
    }

    @Test
    void unaCestaNoAdmiteLineasDeOtroVendedor() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        LineaPedido lineaAjena = new LineaPedido(ID_PRODUCTO_A, new ObjectId(), "Producto", null,
                new BigDecimal("10.00"), BigDecimal.ZERO, 1);

        assertThrows(IllegalArgumentException.class, () -> cesta.establecerLinea(lineaAjena));
    }

    @Test
    void reemplazarLineasRechazaLasDeOtroVendedor() {
        Pedido cesta = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        List<LineaPedido> lineas = List.of(new LineaPedido(ID_PRODUCTO_A, new ObjectId(), "Producto", null,
                new BigDecimal("10.00"), BigDecimal.ZERO, 1));

        assertThrows(IllegalArgumentException.class, () -> cesta.reemplazarLineas(lineas));
    }

    @Test
    void conDireccionYMetodoDePagoSigueSiendoCestaHastaElPago() {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);

        pedido.establecerDatosEntrega(new Document("ciudad", "Madrid"),
                new MetodoPagoPedido(new ObjectId(), "Visa", "4242"));

        assertTrue(pedido.tieneDatosDeEntrega());
        assertTrue(pedido.esCesta());

        pedido.marcarComoPagado();
        assertFalse(pedido.esCesta());
    }

    @Test
    void marcarComoPagadoCambiaElEstadoYGuardaLaFecha() {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);

        pedido.marcarComoPagado();

        assertEquals(EstadoPedido.PAGADO, pedido.getEstado());
        assertNotNull(pedido.getFechaPago());
    }

    @Test
    void unPedidoPagadoYaNoSePuedeModificar() {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        pedido.marcarComoPagado();
        LineaPedido linea = crearLinea(ID_PRODUCTO_A, "10.00", "0", 1);

        assertThrows(IllegalStateException.class, () -> pedido.establecerLinea(linea));
    }

    @Test
    void unPedidoPagadoNoSePuedePagarDeNuevo() {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        pedido.marcarComoPagado();

        assertThrows(IllegalStateException.class, pedido::marcarComoPagado);
    }

    @ParameterizedTest
    @CsvSource({
        "EN_PROCESO, true",
        "PAGADO, true",
        "TRAMITADO, false",
        "FINALIZADO, false",
        "CANCELADO, false"
    })
    void soloSePuedeCancelarAntesDeTramitar(EstadoPedido estado, boolean esperado) {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "estado", estado);

        assertEquals(esperado, pedido.esCancelable());
    }

    private LineaPedido crearLinea(ObjectId productoId, String precio, String descuento, int cantidad) {
        return new LineaPedido(productoId, ID_VENDEDOR, "Producto", null,
                new BigDecimal(precio), new BigDecimal(descuento), cantidad);
    }
}