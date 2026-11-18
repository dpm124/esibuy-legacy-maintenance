package esibuy.tienda.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.service.BusquedaCatalogoService;

@WebMvcTest(BusquedaCatalogoController.class)
class BusquedaCatalogoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private BusquedaCatalogoService busquedaCatalogoService;

    @Test
    @DisplayName("GET /api/productos/catalogo/buscar devuelve respuesta paginada con content, totalElements y totalPages")
    void buscar_conFiltrosYPaginacion_devuelvePaginaYMetadatos() throws Exception {
        ProductoCatalogoDto producto = new ProductoCatalogoDto(
                "aaaaaaaaaaaaaaaaaaaaaaa1",
                "Cafetera Italiana",
                new BigDecimal("19.90"),
                "/imagenes/productos/cafetera.jpg",
                List.of("Hogar"),
                false,
                false,
                4.5);
        PageImpl<ProductoCatalogoDto> pagina = new PageImpl<>(
                List.of(producto), PageRequest.of(1, 12), 25);

        when(busquedaCatalogoService.buscar(eq("cliente-1"), any(FiltroCatalogoDto.class), any(Pageable.class)))
                .thenReturn(pagina);

        mockMvc.perform(get("/api/productos/catalogo/buscar")
                        .param("nombre", "cafe")
                        .param("valoracionMin", "4")
                        .param("page", "1")
                        .param("size", "12")
                        .principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Cafetera Italiana"))
                .andExpect(jsonPath("$.content[0].mediaValoracion").value(4.5))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(12));

        ArgumentCaptor<FiltroCatalogoDto> filtroCaptor = ArgumentCaptor.forClass(FiltroCatalogoDto.class);
        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(busquedaCatalogoService).buscar(eq("cliente-1"), filtroCaptor.capture(), pageableCaptor.capture());
        org.assertj.core.api.Assertions.assertThat(filtroCaptor.getValue().nombre()).isEqualTo("cafe");
        org.assertj.core.api.Assertions.assertThat(filtroCaptor.getValue().valoracionMin()).isEqualTo(4);
        org.assertj.core.api.Assertions.assertThat(pageableCaptor.getValue().getPageNumber()).isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(pageableCaptor.getValue().getPageSize()).isEqualTo(12);
    }

    @Test
    @DisplayName("Parámetros no numéricos devuelven 400 con mensaje neutro sin trazas técnicas")
    void buscar_parametroTipoInvalido_devuelve400Neutro() throws Exception {
        mockMvc.perform(get("/api/productos/catalogo/buscar")
                        .param("valoracionMin", "no-es-numero")
                        .principal(() -> "cliente-1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.estado").value(400))
                .andExpect(jsonPath("$.mensaje").value("Los datos enviados no son válidos"));
    }

    @Test
    @DisplayName("Ante un fallo interno devuelve 500 neutro sin exponer detalles técnicos")
    void buscar_errorInesperado_devuelve500Neutro() throws Exception {
        when(busquedaCatalogoService.buscar(eq("cliente-1"), any(FiltroCatalogoDto.class), any(Pageable.class)))
                .thenThrow(new RuntimeException("MongoTimeoutException: secret-host:27017"));

        mockMvc.perform(get("/api/productos/catalogo/buscar")
                        .principal(() -> "cliente-1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.estado").value(500))
                .andExpect(jsonPath("$.mensaje").value("Ha ocurrido un error interno al procesar la solicitud"));
    }
}
