package esibuy.tienda.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.ValoracionesVendedorDto;
import esibuy.tienda.service.ValoracionVendedorService;

@ExtendWith(MockitoExtension.class)
class ValoracionVendedorControllerTest {

    private static final String ID_VENDEDOR = new ObjectId().toHexString();
    private static final String RUTA = "/api/vendedor/valoraciones";

    @Mock
    private ValoracionVendedorService valoracionVendedorService;

    @InjectMocks
    private ValoracionVendedorController valoracionVendedorController;

    private MockMvc mockMvc;

    @BeforeEach
    void prepararMockMvc() {
        mockMvc = MockMvcBuilders.standaloneSetup(valoracionVendedorController).build();
    }

    @Test
    void consultarValoracionesDevuelveLaNotaMediaYLosRankings() throws Exception {
        when(valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR)).thenReturn(new ValoracionesVendedorDto(
                4.2, 15,
                List.of(new ProductoValoradoDto("p1", "Teclado", "/imagenes/productos/teclado.jpg", 4.8, 9)),
                List.of(new ProductoValoradoDto("p2", "Ratón", null, 3.1, 6))));

        mockMvc.perform(get(RUTA).principal(() -> ID_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notaMedia").value(4.2))
                .andExpect(jsonPath("$.totalValoraciones").value(15))
                .andExpect(jsonPath("$.mejorValorados[0].nombre").value("Teclado"))
                .andExpect(jsonPath("$.mejorValorados[0].media").value(4.8))
                .andExpect(jsonPath("$.peorValorados[0].nombre").value("Ratón"))
                .andExpect(jsonPath("$.peorValorados[0].total").value(6));
    }

    @Test
    void sinValoracionesDevuelveNotaMediaVaciaYRankingsVacios() throws Exception {
        when(valoracionVendedorService.obtenerValoraciones(ID_VENDEDOR))
                .thenReturn(new ValoracionesVendedorDto(null, 0, List.of(), List.of()));

        mockMvc.perform(get(RUTA).principal(() -> ID_VENDEDOR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notaMedia").isEmpty())
                .andExpect(jsonPath("$.totalValoraciones").value(0))
                .andExpect(jsonPath("$.mejorValorados.length()").value(0))
                .andExpect(jsonPath("$.peorValorados.length()").value(0));
    }
}