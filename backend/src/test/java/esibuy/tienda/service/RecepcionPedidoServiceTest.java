package esibuy.tienda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
import esibuy.tienda.model.Pedido;
import esibuy.tienda.repository.PedidoEstadoRepository;
import esibuy.tienda.repository.PedidoRepository;

@ExtendWith(MockitoExtension.class)
class RecepcionPedidoServiceTest {

    private static final ObjectId ID_CLIENTE = new ObjectId();
    private static final ObjectId ID_VENDEDOR = new ObjectId();
    private static final ObjectId ID_PEDIDO = new ObjectId();
    private static final String ID_CLIENTE_TEXTO = ID_CLIENTE.toHexString();
    private static final String ID_PEDIDO_TEXTO = ID_PEDIDO.toHexString();

    @Mock
    private PedidoRepository pedidoRepository;

    @Mock
    private PedidoEstadoRepository pedidoEstadoRepository;

    @InjectMocks
    private RecepcionPedidoService recepcionPedidoService;

    @Test
    void confirmarLaRecepcionDeUnPedidoTramitadoLoFinaliza() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(EstadoPedido.TRAMITADO)),
                        Optional.of(crearPedido(EstadoPedido.FINALIZADO)));
        when(pedidoEstadoRepository.finalizarSiEstaTramitado(ID_PEDIDO, ID_CLIENTE)).thenReturn(true);

        PedidoRespuestaDto respuesta = recepcionPedidoService.confirmarRecepcion(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO);

        assertEquals(EstadoPedido.FINALIZADO.name(), respuesta.estado());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoPedido.class, names = {"EN_PROCESO", "PAGADO", "FINALIZADO", "CANCELADO"})
    void confirmarLaRecepcionDeUnPedidoNoTramitadoLanzaConflicto(EstadoPedido estado) {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(estado)));

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> recepcionPedidoService.confirmarRecepcion(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
        verifyNoInteractions(pedidoEstadoRepository);
    }

    @Test
    void confirmarLaRecepcionDeUnPedidoQueNoEsDelClienteLanzaNoEncontrado() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE)).thenReturn(Optional.empty());

        assertThrows(RecursoNoEncontradoException.class,
                () -> recepcionPedidoService.confirmarRecepcion(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));
    }

    @Test
    void confirmarLaRecepcionDeUnPedidoQueCambiaDeEstadoJustoAntesLanzaConflicto() {
        when(pedidoRepository.findByIdAndClienteId(ID_PEDIDO, ID_CLIENTE))
                .thenReturn(Optional.of(crearPedido(EstadoPedido.TRAMITADO)));
        when(pedidoEstadoRepository.finalizarSiEstaTramitado(ID_PEDIDO, ID_CLIENTE)).thenReturn(false);

        ResponseStatusException excepcion = assertThrows(ResponseStatusException.class,
                () -> recepcionPedidoService.confirmarRecepcion(ID_CLIENTE_TEXTO, ID_PEDIDO_TEXTO));

        assertEquals(HttpStatus.CONFLICT, excepcion.getStatusCode());
    }

    private Pedido crearPedido(EstadoPedido estado) {
        Pedido pedido = Pedido.nuevaCesta(ID_CLIENTE, ID_VENDEDOR);
        ReflectionTestUtils.setField(pedido, "id", ID_PEDIDO);
        ReflectionTestUtils.setField(pedido, "estado", estado);

        return pedido;
    }
}