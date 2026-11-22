package esibuy.tienda.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.tienda.dto.ProductoAdminResumenDto;
import esibuy.tienda.service.ProductoAdminService;

@WebMvcTest(ProductoAdminController.class)
class ProductoAdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProductoAdminService productoAdminService;

    @Test
    void obtenerProductos_pasaFiltrosYPaginacionYDevuelveMetadatos() throws Exception {
        ProductoAdminResumenDto producto = new ProductoAdminResumenDto(
                "producto-1", "Teclado", new BigDecimal("29.90"), 4, true,
                "/imagen.jpg", "vendedor-1", "Tienda Ana", "ana@example.com", "ACTIVO");
        when(productoAdminService.obtenerProductos(
                eq(true), eq("ACTIVO"), eq(null), eq("teclado"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(producto), PageRequest.of(1, 10), 25));

        mockMvc.perform(get("/api/admin/productos")
                        .param("disponible", "true")
                        .param("estadoVendedor", "ACTIVO")
                        .param("busqueda", "teclado")
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Teclado"))
                .andExpect(jsonPath("$.totalElements").value(25))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.number").value(1))
                .andExpect(jsonPath("$.size").value(10));

        org.mockito.ArgumentCaptor<Pageable> pageable = org.mockito.ArgumentCaptor.forClass(Pageable.class);
        verify(productoAdminService).obtenerProductos(
                eq(true), eq("ACTIVO"), eq(null), eq("teclado"), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(10);
    }
}
