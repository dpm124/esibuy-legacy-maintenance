package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoEstadoRepository;
import esibuy.tienda.repository.PedidoRepository;
import esibuy.tienda.repository.ProductoStockRepository;

@ExtendWith(MockitoExtension.class)
class CancelarPedidoServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PEDIDO = new ObjectId();
    private static final ObjectId ID_PRODUCTO = new ObjectId();
    private static final String ID_CLIENTE_TEXTO = ID_CLIENTE.toHexString();
    private static final String ID_PEDIDO_TEXTO = ID_PEDIDO.toHexString();

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PedidoEstadoRepository pedidoEstadoRepository;

    @Mock
    private ProductoStockRepository productoStockRepository;

    @InjectMocks
    private CancelarPedidoService cancelarPedidoService;

    @Test
    void cancelarUnPedidoPagadoRepoOneElStock() {
        Pedido pagado = crearPedido(EstadoPedido.PAGADO);
        Pedido cancelado = crearPedido(EstadoPedido.CANCELADO);
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(pagado), Optional.of(cancelado));
        when(pedidoEstadoRepository.cancelarSiEsCancelable(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.of(pagado));

        PedidoRespuestaDto respuesta = cancelarPedidoService.cancelarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);

        assertEquals(EstadoPedido.CANCELADO.name(), respuesta.estado());
        verify(productoStockRepository).reponer(ID_PRODUCTO, 2);
    }

    @Test
    void cancelarUnaCestaEnProcesoLanzaConflictoSinCambiarNada() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(EstadoPedido.EN_PROCESO)));

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cancelarPedidoService.cancelarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        assertEquals("No se puede cancelar una cesta abierta como si fuera un pedido", excepcion.getReason());
        verifyNoInteractions(pedidoEstadoRepository);
        verifyNoInteractions(productoStockRepository);
    }

    @Test
    void cancelarUnPedidoTramitadoLanzaConflictoSinCambiarNada() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(EstadoPedido.TRAMITADO)));

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cancelarPedidoService.cancelarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verifyNoInteractions(pedidoEstadoRepository);
        verify(productoStockRepository, never()).reponer(ID_PRODUCTO, 2);
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedido.class, names = {"FINALIZADO", "CANCELADO"})
    void cancelarUnPedidoYaCerradoLanzaConflicto(EstadoPedido estado) {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(estado)));

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cancelarPedidoService.cancelarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verifyNoInteractions(pedidoEstadoRepository);
    }

    @Test
    void siElVendedorLoTramitaJustoAntesLaCancelacionAtomicaLanzaConflicto() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(EstadoPedido.PAGADO)));
        when(pedidoEstadoRepository.cancelarSiEsCancelable(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> cancelarPedidoService.cancelarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verifyNoInteractions(productoStockRepository);
    }

    @Test
    void cancelarUnPedidoQueNoEsDelClienteLanzaNoEncontrado() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> cancelarPedidoService.cancelarPedido(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));
    }

    private Pedido crearPedido(EstadoPedido estado) {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "id", ID_PEDIDO);
        pedido.establecerLinea(new LineaPedido(ID_PRODUCTO, ID_VENDEDOR, "Teclado", null,
                new BigDecimal("20.00"), BigDecimal.ZERO, 2));
        ReflectionTestUtils.setField(pedido, "estado", estado);

        return pedido;
    }
}