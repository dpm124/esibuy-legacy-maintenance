package esibuy.tienda.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import esibuy.tienda.dto.PedidoRespuestaDto;
import esibuy.tienda.dto.RealizarPedidoDto;
import esibuy.tienda.service.CancelarPedidoService;
import esibuy.tienda.service.PagoPedidoService;
import esibuy.tienda.service.PedidoService;
import esibuy.tienda.service.RecepcionPedidoService;

@ExtendWith(MockitoExtension.class)
class PedidoControllerTest {

    private static final String ID_CLIENTE = new ObjectId().toHexString();
    private static final String ID_PEDIDO = new ObjectId().toHexString();

    @Mock
    private PedidoService pedidoService;

    @Mock
    private PagoPedidoService pagoPedidoService;

    @Mock
    private CancelarPedidoService cancelarPedidoService;

    @Mock
    private RecepcionPedidoService recepcionPedidoService;

    @InjectMocks
    private PedidoController pedidoController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(pedidoController).build();
    }

    @Test
    void listarPedidosDevuelveElHistorialYLosPedidosEnCurso() throws Exception {
        when(pedidoService.listarPedidos(ID_CLIENTE))
                .thenReturn(List.of(crearRespuesta("FINALIZADO"), crearRespuesta("PAGADO")));

        mockMvc.perform(get("/api/pedidos").principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].estado").value("FINALIZADO"));
    }

    @Test
    void confirmarElPedidoConDatosValidosDevuelveElPedido() throws Exception {
        when(pedidoService.realizarPedido(eq(ID_CLIENTE), eq(ID_PEDIDO), any(RealizarPedidoDto.class)))
                .thenReturn(crearRespuesta("EN_PROCESO"));

        mockMvc.perform(post("/api/pedidos/" + ID_PEDIDO + "/confirmacion").principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccionId\":\"" + new ObjectId().toHexString()
                                + "\",\"metodoPagoId\":\"" + new ObjectId().toHexString() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("EN_PROCESO"));
    }

    @Test
    void confirmarElPedidoSinMetodoDePagoDevuelveBadRequest() throws Exception {
        mockMvc.perform(post("/api/pedidos/" + ID_PEDIDO + "/confirmacion").principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"direccionId\":\"" + new ObjectId().toHexString() + "\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(pedidoService);
    }

    @Test
    void pagarUnPedidoDevuelveElPedidoPagado() throws Exception {
        when(pagoPedidoService.pagarPedido(ID_CLIENTE, ID_PEDIDO)).thenReturn(crearRespuesta("PAGADO"));

        mockMvc.perform(post("/api/pedidos/" + ID_PEDIDO + "/pago").principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("PAGADO"));
    }

    @Test
    void cancelarUnPedidoDevuelveElPedidoCancelado() throws Exception {
        when(cancelarPedidoService.cancelarPedido(ID_CLIENTE, ID_PEDIDO)).thenReturn(crearRespuesta("CANCELADO"));

        mockMvc.perform(post("/api/pedidos/" + ID_PEDIDO + "/cancelacion").principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("CANCELADO"));
    }

    @Test
    void cancelarUnPedidoTramitadoDevuelveConflicto() throws Exception {
        when(cancelarPedidoService.cancelarPedido(ID_CLIENTE, ID_PEDIDO))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Ya tramitado"));

        mockMvc.perform(post("/api/pedidos/" + ID_PEDIDO + "/cancelacion").principal(() -> ID_CLIENTE))
                .andExpect(status().isConflict());
    }

    @Test
    void confirmarLaRecepcionDevuelveElPedidoFinalizado() throws Exception {
        when(recepcionPedidoService.confirmarRecepcion(ID_CLIENTE, ID_PEDIDO)).thenReturn(crearRespuesta("FINALIZADO"));

        mockMvc.perform(post("/api/pedidos/" + ID_PEDIDO + "/recepcion").principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value("FINALIZADO"));
    }

    private PedidoRespuestaDto crearRespuesta(String estado) {
        return new PedidoRespuestaDto(ID_PEDIDO, estado, List.of(), BigDecimal.TEN, null, null, null, null, null, null);
    }
}