package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoStockRepository;

@ExtendWith(MockitoExtension.class)
class PagoPedidoServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PEDIDO = new ObjectId();
    private static final ObjectId ID_PRODUCTO_A = new ObjectId();
    private static final ObjectId ID_PRODUCTO_B = new ObjectId();
    private static final String ID_CLIENTE_TEXTO = ID_CLIENTE.toHexString();
    private static final String ID_PEDIDO_TEXTO = ID_PEDIDO.toHexString();

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private ProductoStockRepository productoStockRepository;

    @InjectMocks
    private PagoPedidoService pagoPedidoService;

    @Test
    void pagarUnPedidoConfirmadoReservaElStockYLoMarcaComoPagado() {
        prepararPedido(crearPedidoConfirmado());
        when(productoStockRepository.descontar(ID_PRODUCTO_A, 2)).thenReturn(true);
        when(productoStockRepository.descontar(ID_PRODUCTO_B, 1)).thenReturn(true);
        when(pedidoRepository.save(any(Pedido.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        PedidoRespuestaDto respuesta = pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);

        assertEquals(EstadoPedido.PAGADO.name(), respuesta.estado());
        verify(productoStockRepository).descontar(ID_PRODUCTO_A, 2);
        verify(productoStockRepository).descontar(ID_PRODUCTO_B, 1);
    }

    @Test
    void siFaltaStockDeUnProductoSeRepoOneLoYaReservadoYNoSePaga() {
        prepararPedido(crearPedidoConfirmado());
        when(productoStockRepository.descontar(ID_PRODUCTO_A, 2)).thenReturn(true);
        when(productoStockRepository.descontar(ID_PRODUCTO_B, 1)).thenReturn(false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verify(productoStockRepository).revertirDescuento(ID_PRODUCTO_A, 2);
        verify(pedidoRepository, never()).save(any(Pedido.class));
    }

    @Test
    void pagarUnPedidoSinDireccionNiMetodoDePagoLanzaConflicto() {
        Pedido pedido = crearPedidoSinDatosDeEntrega();
        prepararPedido(pedido);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verify(productoStockRepository, never()).descontar(any(ObjectId.class), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void pagarUnPedidoSinProductosLanzaConflicto() {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "id", ID_PEDIDO);
        pedido.establecerDatosEntrega(new Document("ciudad", "Madrid"),
                new MetodoPagoPedido(new ObjectId(), "Visa", "4242"));
        prepararPedido(pedido);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void pagarUnPedidoQueYaEstaPagadoLanzaConflicto() {
        Pedido pedido = crearPedidoConfirmado();
        pedido.marcarComoPagado();
        prepararPedido(pedido);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    @Test
    void pagarUnPedidoQueNoEsDelClienteLanzaNoEncontrado() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));
    }

    private void prepararPedido(Pedido pedido) {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.of(pedido));
    }

    private Pedido crearPedidoSinDatosDeEntrega() {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "id", ID_PEDIDO);
        pedido.establecerLinea(crearLinea(ID_PRODUCTO_A, 2));

        return pedido;
    }

    private Pedido crearPedidoConfirmado() {
        Pedido pedido = crearPedidoSinDatosDeEntrega();
        pedido.establecerLinea(crearLinea(ID_PRODUCTO_B, 1));
        pedido.establecerDatosEntrega(new Document("ciudad", "Madrid"),
                new MetodoPagoPedido(new ObjectId(), "Visa", "4242"));

        return pedido;
    }

    private LineaPedido crearLinea(ObjectId productoId, int cantidad) {
        return new LineaPedido(productoId, ID_VENDEDOR, "Producto", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, cantidad);
    }
}