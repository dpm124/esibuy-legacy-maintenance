package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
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
import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.model.EstadoPedido;
import esibuy.tienda.model.LineaPedido;
import esibuy.tienda.model.MetodoPagoPedido;
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoEstadoRepository;
import esibuy.tienda.repository.PedidoRepository;

@ExtendWith(MockitoExtension.class)
class PedidoVendedorServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_PEDIDO = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_OTRO_VENDEDOR = new ObjectId();
    private static final String ID_VENDEDOR_TEXTO = ID_VENDEDOR.toHexString();
    private static final String ID_PEDIDO_TEXTO = ID_PEDIDO.toHexString();

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PedidoEstadoRepository pedidoEstadoRepository;

    @InjectMocks
    private PedidoVendedorService pedidoVendedorService;

    @Test
    void listarPedidosPendientesDevuelveLosPedidosPagadosDelVendedor() {
        when(pedidoRepository.findByVendedorIdAndEstadoOrderByFechaPagoAsc(ID_VENDEDOR, EstadoPedido.PAGADO))
                .thenReturn(List.of(crearPedidoPagado(ID_VENDEDOR)));

        List<PedidoVendedorDto> pedidos = pedidoVendedorService.listarPedidosPendientes(ID_VENDEDOR_TEXTO);

        assertEquals(1, pedidos.size());
        assertEquals(new BigDecimal("40.00"), pedidos.get(0).total());
        assertEquals("Calle Mayor 1", pedidos.get(0).direccionEnvio());
    }

    @Test
    void listarHistorialDevuelveLosPedidosFinalizadosDelVendedor() {
        Pedido finalizado = crearPedidoPagado(ID_VENDEDOR);
        ReflectionTestUtils.setField(finalizado, "estado", EstadoPedido.FINALIZADO);
        when(pedidoRepository.findByVendedorIdAndEstadoOrderByFechaFinalizacionDesc(
                ID_VENDEDOR, EstadoPedido.FINALIZADO)).thenReturn(List.of(finalizado));

        List<PedidoVendedorDto> historial = pedidoVendedorService.listarHistorial(ID_VENDEDOR_TEXTO);

        assertEquals(1, historial.size());
        assertEquals(new BigDecimal("40.00"), historial.get(0).total());
    }

    @Test
    void listarHistorialSinPedidosFinalizadosDevuelveUnaListaVacia() {
        when(pedidoRepository.findByVendedorIdAndEstadoOrderByFechaFinalizacionDesc(
                ID_VENDEDOR, EstadoPedido.FINALIZADO)).thenReturn(List.of());

        assertEquals(0, pedidoVendedorService.listarHistorial(ID_VENDEDOR_TEXTO).size());
    }

    @Test
    void tramitarPedidoCambiaElEstadoDelPedidoDelVendedor() {
        when(pedidoRepository.findById(ID_PEDIDO)).thenReturn(Optional.of(crearPedidoPagado(ID_VENDEDOR)));
        when(pedidoEstadoRepository.tramitarSiEstaPagado(ID_PEDIDO, ID_VENDEDOR)).thenReturn(true);

        pedidoVendedorService.tramitarPedido(ID_VENDEDOR_TEXTO, ID_PEDIDO_TEXTO);

        verify(pedidoEstadoRepository).tramitarSiEstaPagado(ID_PEDIDO, ID_VENDEDOR);
    }

    @Test
    void tramitarUnPedidoQueNoExisteLanzaNoEncontrado() {
        when(pedidoRepository.findById(ID_PEDIDO)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> pedidoVendedorService.tramitarPedido(ID_VENDEDOR_TEXTO, ID_PEDIDO_TEXTO));

        verifyNoInteractions(pedidoEstadoRepository);
    }

    @Test
    void tramitarUnPedidoDeOtroVendedorLanzaNoEncontrado() {
        when(pedidoRepository.findById(ID_PEDIDO)).thenReturn(Optional.of(crearPedidoPagado(ID_OTRO_VENDEDOR)));

        assertThrows(RecursoNoEncontradoException.class,
                () -> pedidoVendedorService.tramitarPedido(ID_VENDEDOR_TEXTO, ID_PEDIDO_TEXTO));

        verifyNoInteractions(pedidoEstadoRepository);
    }

    @Test
    void tramitarUnPedidoQueYaNoEstaPagadoLanzaConflicto() {
        when(pedidoRepository.findById(ID_PEDIDO)).thenReturn(Optional.of(crearPedidoPagado(ID_VENDEDOR)));
        when(pedidoEstadoRepository.tramitarSiEstaPagado(ID_PEDIDO, ID_VENDEDOR)).thenReturn(false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> pedidoVendedorService.tramitarPedido(ID_VENDEDOR_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    private Pedido crearPedidoPagado(ObjectId vendedorId) {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, vendedorId);
        ReflectionTestUtils.setField(pedido, "id", ID_PEDIDO);
        pedido.establecerLinea(new LineaPedido(new ObjectId(), vendedorId, "Producto", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, 2));
        pedido.establecerDatosEntrega(new Document("descripcion", "Calle Mayor 1"),
                new MetodoPagoPedido(new ObjectId(), "Visa", "4242"));
        pedido.marcarComoPagado();

        return pedido;
    }
}