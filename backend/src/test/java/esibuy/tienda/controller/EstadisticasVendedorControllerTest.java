package esibuy.tienda.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.service.EstadisticasService;

@ExtendWith(MockitoExtension.class)
class EstadisticasVendedorControllerTest {

    private static final String ID_VENDEDOR = new ObjectId().toHexString();
    private static final String ID_PRODUCTO = new ObjectId().toHexString();
    private static final String RUTA = "/api/vendedor/estadisticas/productos";

    @Mock
    private EstadisticasService estadisticasService;

    @InjectMocks
    private EstadisticasVendedorController estadisticasVendedorController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(estadisticasVendedorController).build();
    }

    @Test
    void obtenerMasVendidosDevuelveElRankingDelVendedorAutenticado() throws Exception {
        when(estadisticasService.obtenerMasVendidos(ID_VENDEDOR))
                .thenReturn(List.of(crearEstadistica()));

        mockMvc.perform(get(RUTA + "/mas-vendidos").principal(() -> ID_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].productoId").value(ID_PRODUCTO))
                .andExpect(jsonPath("$[0].nombre").value("Teclado"))
                .andExpect(jsonPath("$[0].unidadesVendidas").value(4))
                .andExpect(jsonPath("$[0].importeTotal").value(59.96));

        verify(estadisticasService).obtenerMasVendidos(ID_VENDEDOR);
    }

    @Test
    void obtenerMenosVendidosDevuelveElRankingDelVendedorAutenticado() throws Exception {
        when(estadisticasService.obtenerMenosVendidos(ID_VENDEDOR))
                .thenReturn(List.of(crearEstadistica()));

        mockMvc.perform(get(RUTA + "/menos-vendidos").principal(() -> ID_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Teclado"));

        verify(estadisticasService).obtenerMenosVendidos(ID_VENDEDOR);
    }

    private EstadisticaProductoDto crearEstadistica() {
        return new EstadisticaProductoDto(
                ID_PRODUCTO, "Teclado", "/imagenes/teclado.jpg", 4, new BigDecimal("59.96"));
    }
}
