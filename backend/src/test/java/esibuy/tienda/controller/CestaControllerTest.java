package esibuy.tienda.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import esibuy.tienda.dto.AnadirProductoDto;
import esibuy.tienda.dto.CestaRespuestaDto;
import esibuy.tienda.service.CestaService;

@ExtendWith(MockitoExtension.class)
class CestaControllerTest {

    private static final String ID_CLIENTE = new ObjectId().toHexString();
    private static final String ID_PRODUCTO = new ObjectId().toHexString();
    private static final CestaRespuestaDto CESTA_VACIA = new CestaRespuestaDto(List.of(), 0);

    @Mock
    private CestaService cestaService;

    @InjectMocks
    private CestaController cestaController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(cestaController).build();
    }

    @Test
    void obtenerLaCestaDevuelveLasTiendasDelCliente() throws Exception {
        when(cestaService.obtenerCesta(ID_CLIENTE)).thenReturn(CESTA_VACIA);

        mockMvc.perform(get("/api/cesta").principal(() -> ID_CLIENTE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.numeroArticulos").value(0))
                .andExpect(jsonPath("$.tiendas").isEmpty());
    }

    @Test
    void anadirUnProductoValidoDevuelveLaCesta() throws Exception {
        when(cestaService.anadirProducto(eq(ID_CLIENTE), any(AnadirProductoDto.class))).thenReturn(CESTA_VACIA);

        mockMvc.perform(post("/api/cesta/lineas").principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productoId\":\"" + ID_PRODUCTO + "\",\"cantidad\":2}"))
                .andExpect(status().isOk());
    }

    @Test
    void anadirUnProductoConIdNoValidoDevuelveBadRequest() throws Exception {
        mockMvc.perform(post("/api/cesta/lineas").principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productoId\":\"no-es-un-id\",\"cantidad\":1}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(cestaService);
    }

    @Test
    void modificarUnaCantidadMayorQueElMaximoDevuelveBadRequest() throws Exception {
        mockMvc.perform(put("/api/cesta/lineas/" + ID_PRODUCTO).principal(() -> ID_CLIENTE)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cantidad\":100}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(cestaService);
    }

    @Test
    void eliminarUnProductoDevuelveLaCestaActualizada() throws Exception {
        when(cestaService.eliminarProducto(ID_CLIENTE, ID_PRODUCTO)).thenReturn(CESTA_VACIA);

        mockMvc.perform(delete("/api/cesta/lineas/" + ID_PRODUCTO).principal(() -> ID_CLIENTE))
                .andExpect(status().isOk());
    }
}