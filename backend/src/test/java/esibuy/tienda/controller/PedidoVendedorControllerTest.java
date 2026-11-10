package esibuy.tienda.controller;

import static org.mockito.Mockito.verify;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;
import static org.mockito.Mockito.doThrow;

import esibuy.tienda.dto.PedidoVendedorDto;
import esibuy.tienda.service.PedidoVendedorService;

@ExtendWith(MockitoExtension.class)
class PedidoVendedorControllerTest {

    private static final String ID_VENDEDOR = new ObjectId().toHexString();
    private static final String ID_PEDIDO = new ObjectId().toHexString();

    @Mock
    private PedidoVendedorService pedidoVendedorService;

    @InjectMocks
    private PedidoVendedorController pedidoVendedorController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(pedidoVendedorController).build();
    }

    @Test
    void listarLosPedidosPendientesDevuelveLosPagadosDeLaTienda() throws Exception {
        when(pedidoVendedorService.listarPedidosPendientes(ID_VENDEDOR)).thenReturn(List.of(crearVista()));

        mockMvc.perform(get("/api/vendedor/pedidos").principal(() -> ID_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].direccionEnvio").value("Calle Mayor, 1"));
    }

    @Test
    void tramitarUnPedidoResponde204SinCuerpo() throws Exception {
        mockMvc.perform(post("/api/vendedor/pedidos/" + ID_PEDIDO + "/tramitacion").principal(() -> ID_VENDEDOR))
                .andExpect(status().isNoContent());

        verify(pedidoVendedorService).tramitarPedido(ID_VENDEDOR, ID_PEDIDO);
    }

    @Test
    void tramitarUnPedidoQueYaNoEstaPagadoDevuelveConflicto() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Ya no está pendiente"))
                .when(pedidoVendedorService).tramitarPedido(ID_VENDEDOR, ID_PEDIDO);

        mockMvc.perform(post("/api/vendedor/pedidos/" + ID_PEDIDO + "/tramitacion").principal(() -> ID_VENDEDOR))
                .andExpect(status().isConflict());
    }

    @Test
    void elHistorialDevuelveLosPedidosFinalizadosDeLaTienda() throws Exception {
        when(pedidoVendedorService.listarHistorial(ID_VENDEDOR)).thenReturn(List.of(crearVista(), crearVista()));

        mockMvc.perform(get("/api/vendedor/pedidos/historial").principal(() -> ID_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
    }

    private PedidoVendedorDto crearVista() {
        return new PedidoVendedorDto(ID_PEDIDO, null, null, List.of(), BigDecimal.TEN, "Calle Mayor, 1");
    }
}