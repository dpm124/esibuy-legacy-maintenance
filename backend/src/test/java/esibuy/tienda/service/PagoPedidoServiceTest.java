package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicBoolean;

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
import esibuy.tienda.repository.PedidoEstadoRepository;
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
    private PedidoEstadoRepository pedidoEstadoRepository;

    @Mock
    private ProductoStockRepository productoStockRepository;

    @InjectMocks
    private PagoPedidoService pagoPedidoService;

    @Test
    void pagarUnPedidoConfirmadoReservaElStockYLoMarcaComoPagado() {
        Pedido pedido = crearPedidoConfirmado();
        prepararPedido(pedido);
        prepararPagoAtomico(pedido);
        when(productoStockRepository.descontar(ID_PRODUCTO_A, 2)).thenReturn(true);
        when(productoStockRepository.descontar(ID_PRODUCTO_B, 1)).thenReturn(true);

        PedidoRespuestaDto respuesta = pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);

        assertEquals(EstadoPedido.PAGADO.name(), respuesta.estado());
        verify(productoStockRepository).descontar(ID_PRODUCTO_A, 2);
        verify(productoStockRepository).descontar(ID_PRODUCTO_B, 1);
    }

    @Test
    void siFaltaStockDeUnProductoSeRepoOneLoYaReservadoYNoSePaga() {
        Pedido pedido = crearPedidoConfirmado();
        prepararPedido(pedido);
        prepararPagoAtomico(pedido);
        when(productoStockRepository.descontar(ID_PRODUCTO_A, 2)).thenReturn(true);
        when(productoStockRepository.descontar(ID_PRODUCTO_B, 1)).thenReturn(false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verify(productoStockRepository).revertirDescuento(ID_PRODUCTO_A, 2);
        verify(pedidoEstadoRepository).devolverAProcesoSiSiguePagado(ID_PEDIDO, ID_CLIENTE);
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
        org.junit.jupiter.api.Assertions.assertTrue(excepcion.getReason().contains("abonado"));
        verify(productoStockRepository, never()).descontar(any(ObjectId.class), anyInt());
    }

    @Test
    void dosPagosSimultaneosSoloDescuentanElStockUnaVez() throws Exception {
        Pedido pedido = crearPedidoConfirmado();
        prepararPedido(pedido);
        AtomicBoolean reclamado = new AtomicBoolean();
        when(pedidoEstadoRepository.marcarComoPagadoSiEstaEnProceso(ID_PEDIDO, ID_CLIENTE))
                .thenAnswer(invocacion -> {
                    if (!reclamado.compareAndSet(false, true)) {
                        return Optional.empty();
                    }
                    pedido.marcarComoPagado();
                    return Optional.of(pedido);
                });
        when(productoStockRepository.descontar(ID_PRODUCTO_A, 2)).thenReturn(true);
        when(productoStockRepository.descontar(ID_PRODUCTO_B, 1)).thenReturn(true);

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            CyclicBarrier inicio = new CyclicBarrier(2);
            List<Future<PedidoRespuestaDto>> pagos = executor.invokeAll(List.of(
                    () -> {
                        inicio.await();
                        return pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);
                    },
                    () -> {
                        inicio.await();
                        return pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);
                    }));

            int exitosos = 0;
            List<Throwable> rechazos = new ArrayList<>();
            for (Future<PedidoRespuestaDto> pago : pagos) {
                try {
                    assertEquals(EstadoPedido.PAGADO.name(), pago.get().estado());
                    exitosos++;
                } catch (ExecutionException excepcion) {
                    rechazos.add(excepcion.getCause());
                }
            }

            assertEquals(1, exitosos);
            assertEquals(1, rechazos.size());
            assertEquals(HttpStatus.CONFLICT, ((ResponseStatusException) rechazos.get(0)).getStatusCode());
            org.junit.jupiter.api.Assertions.assertTrue(rechazos.get(0).getMessage().contains("abonado"));
            verify(productoStockRepository, times(1)).descontar(ID_PRODUCTO_A, 2);
            verify(productoStockRepository, times(1)).descontar(ID_PRODUCTO_B, 1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void pagarUnPedidoQueNoEsDelClienteLanzaNoEncontrado() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));
    }

    @Test
    void pagarUnPedidoDeOtroClienteDevuelveForbidden() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());
        when(pedidoRepository.existsById(ID_PEDIDO)).thenReturn(true);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pagoPedidoService.pagarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.FORBIDDEN, excepcion.getStatusCode());
    }

    private void prepararPedido(Pedido pedido) {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.of(pedido));
    }

    private void prepararPagoAtomico(Pedido pedido) {
        when(pedidoEstadoRepository.marcarComoPagadoSiEstaEnProceso(ID_PEDIDO, ID_CLIENTE))
                .thenAnswer(invocacion -> {
                    pedido.marcarComoPagado();
                    return Optional.of(pedido);
                });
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