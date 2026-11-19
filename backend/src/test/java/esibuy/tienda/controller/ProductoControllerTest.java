package esibuy.tienda.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoCrearDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.dto.ProductoRespuestaDto;
import esibuy.tienda.dto.ProductoVendedorDetalleDto;
import esibuy.tienda.service.ProductoService;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProductoController.class)
class ProductoControllerTest {

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private ProductoService productoService;

        @Test
        @DisplayName("Un vendedor que envía un producto válido recibe 201 con el producto creado")
        void crearProducto_datosValidos_devuelve201() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String categoriaId = new ObjectId().toHexString();
                String cuerpo = """
                                {
                                  "nombre": "Auriculares Bluetooth",
                                  "descripcion": "Inalámbricos",
                                  "precio": 49.99,
                                  "stock": 50,
                                  "disponible": true,
                                  "categorias": ["%s"]
                                }
                                """.formatted(categoriaId);
                when(productoService.crearProducto(any(ProductoCrearDto.class), eq(vendedorId), any(MultipartFile.class)))
                                .thenReturn(new ProductoRespuestaDto("Auriculares Bluetooth"));

                mockMvc.perform(peticionCrear(cuerpo).principal(() -> vendedorId))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.nombre").value("Auriculares Bluetooth"));
        }

        @Test
        @DisplayName("Un producto con datos inválidos recibe 400 y no llega al servicio")
        void crearProducto_precioNegativo_devuelve400() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String categoriaId = new ObjectId().toHexString();
                String cuerpo = """
                                {
                                  "nombre": "Auriculares Bluetooth",
                                  "precio": -1,
                                  "stock": 50,
                                  "disponible": true,
                                  "categorias": ["%s"]
                                }
                                """.formatted(categoriaId);

                mockMvc.perform(peticionCrear(cuerpo).principal(() -> vendedorId))
                                .andExpect(status().isBadRequest());

                verifyNoInteractions(productoService);
        }

        @Test
        @DisplayName("El endpoint devuelve los datos de gestión del producto")
        void obtenerDetalleVendedor_productoPropio_devuelveDetalle() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String productoId = new ObjectId().toHexString();
                when(productoService.obtenerDetalleVendedor(vendedorId, productoId))
                                .thenReturn(new ProductoVendedorDetalleDto(
                                                productoId,
                                                "Teclado mecánico",
                                                "Teclado compacto",
                                                new java.math.BigDecimal("79.90"),
                                                "/imagenes/productos/teclado-mecanico.jpg",
                                                java.util.List.of("Informática"),
                                                java.util.List.of(new ObjectId().toHexString()),
                                                7,
                                                false,
                                                false,
                                                new java.math.BigDecimal("10.00"),
                                                new java.math.BigDecimal("15.00"),
                                                java.time.Instant.parse("2026-10-22T12:00:00Z")));

                mockMvc.perform(get("/api/productos/mis-productos/{id}", productoId)
                                .principal(() -> vendedorId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(productoId))
                                .andExpect(jsonPath("$.nombre").value("Teclado mecánico"))
                                .andExpect(jsonPath("$.categorias[0]").value("Informática"))
                                .andExpect(jsonPath("$.stock").value(7))
                                .andExpect(jsonPath("$.disponible").value(false))
                                .andExpect(jsonPath("$.descuento").value(10.0))
                                .andExpect(jsonPath("$.descuentoPremium").value(15.0))
                                .andExpect(jsonPath("$.fechaCreacion").value("2026-10-22T12:00:00Z"));
        }

        @Test
        @DisplayName("El endpoint permite modificar un producto del vendedor y devuelve los datos actualizados")
        void modificarProducto_productoPropio_devuelveDetalleActualizado() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String productoId = new ObjectId().toHexString();
                String categoriaId = new ObjectId().toHexString();
                String cuerpo = """
                                {
                                  "nombre": "Auriculares actualizados",
                                  "descripcion": "Con cancelación de ruido",
                                  "precio": 59.99,
                                  "descuento": 5,
                                  "descuentoPremium": 10,
                                  "stock": 15,
                                  "disponible": true,
                                  "imagen": "/imagenes/productos/auriculares.jpg",
                                  "categorias": ["%s"],
                                  "soloPremium": true
                                }
                                """.formatted(categoriaId);
                when(productoService.modificarProducto(any(ProductoModificarDto.class), eq(vendedorId), eq(productoId)))
                                .thenReturn(new ProductoVendedorDetalleDto(
                                                productoId, "Auriculares actualizados", "Con cancelación de ruido",
                                                new java.math.BigDecimal("59.99"),
                                                "/imagenes/productos/auriculares.jpg",
                                                java.util.List.of("Informática"), java.util.List.of(categoriaId),
                                                15, true, true,
                                                new java.math.BigDecimal("5"), new java.math.BigDecimal("10"),
                                                java.time.Instant.parse("2026-10-22T12:00:00Z")));

                mockMvc.perform(put("/api/productos/mis-productos/{id}", productoId)
                                .principal(() -> vendedorId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cuerpo))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.id").value(productoId))
                                .andExpect(jsonPath("$.nombre").value("Auriculares actualizados"))
                                .andExpect(jsonPath("$.stock").value(15))
                                .andExpect(jsonPath("$.disponible").value(true))
                                .andExpect(jsonPath("$.soloPremium").value(true))
                                .andExpect(jsonPath("$.idsCategorias[0]").value(categoriaId));
        }

        @Test
        @DisplayName("El endpoint rechaza valores inválidos y campos no editables")
        void modificarProducto_datosNoPermitidos_devuelve400() throws Exception {
                String vendedorId = new ObjectId().toHexString();
                String productoId = new ObjectId().toHexString();
                String categoriaId = new ObjectId().toHexString();

                mockMvc.perform(put("/api/productos/mis-productos/{id}", productoId)
                                .principal(() -> vendedorId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "nombre": "Auriculares",
                                                  "precio": -1,
                                                  "stock": 2,
                                                  "disponible": true,
                                                  "categorias": ["%s"],
                                                  "soloPremium": false
                                                }
                                                """.formatted(categoriaId)))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(put("/api/productos/mis-productos/{id}", productoId)
                                .principal(() -> vendedorId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "nombre": "Auriculares",
                                                  "precio": 10,
                                                  "stock": 2,
                                                  "disponible": true,
                                                  "categorias": ["%s"],
                                                  "soloPremium": false,
                                                  "vendedorId": "%s"
                                                }
                                                """.formatted(categoriaId, vendedorId)))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(put("/api/productos/mis-productos/{id}", productoId)
                                .principal(() -> vendedorId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                                {
                                                  "nombre": "Auriculares",
                                                  "precio": 10,
                                                  "stock": -1,
                                                  "disponible": true,
                                                  "categorias": ["%s"],
                                                  "soloPremium": false
                                                }
                                                """.formatted(categoriaId)))
                                .andExpect(status().isBadRequest());
                verifyNoInteractions(productoService);
        }


    private static MockMultipartHttpServletRequestBuilder peticionCrear(String cuerpo) {
        return multipart("/api/productos")
                .file(new MockMultipartFile(
                        "datos", "", MediaType.APPLICATION_JSON_VALUE,
                        cuerpo.getBytes(StandardCharsets.UTF_8)))
                .file(new MockMultipartFile(
                        "imagen", "producto.png", MediaType.IMAGE_PNG_VALUE,
                        new byte[] {1, 2, 3}));
    }

    @Test
    @DisplayName("Un vendedor puede sustituir la imagen de su producto")
    void cambiarImagenProducto_imagenValida_devuelve200() throws Exception {
        String vendedorId = new ObjectId().toHexString();
        String productoId = new ObjectId().toHexString();
        String rutaNueva = "/api/imagenes/productos/nueva-imagen.png";

        MockMultipartFile imagen = new MockMultipartFile(
                "imagen",
                "producto.png",
                MediaType.IMAGE_PNG_VALUE,
                new byte[] {1, 2, 3}
        );

        ProductoVendedorDetalleDto respuesta = new ProductoVendedorDetalleDto(
                productoId,
                "Teclado",
                "Teclado mecánico",
                new java.math.BigDecimal("49.99"),
                rutaNueva,
                java.util.List.of(),
                java.util.List.of(),
                5,
                true,
                false,
                null,
                null,
                java.time.Instant.now()
        );

        when(productoService.cambiarImagenProducto(
                eq(vendedorId),
                eq(productoId),
                any(MultipartFile.class)))
                .thenReturn(respuesta);

        mockMvc.perform(
                multipart("/api/productos/mis-productos/{id}/imagen", productoId)
                        .file(imagen)
                        .principal(() -> vendedorId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imagen").value(rutaNueva))
                .andExpect(jsonPath("$.nombre").value("Teclado"));

        verify(productoService).cambiarImagenProducto(
                eq(vendedorId),
                eq(productoId),
                any(MultipartFile.class));
    }

    @Test
    @DisplayName("GET /api/productos/catalogo devuelve página de productos con totalElements y totalPages")
    void obtenerCatalogo_devuelvePaginaConMetadatos() throws Exception {
        ProductoCatalogoDto producto = new ProductoCatalogoDto(
                new ObjectId().toHexString(), "Teclado", new java.math.BigDecimal("29.99"), null);
        when(productoService.obtenerCatalogo(eq("cliente-1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of(producto), PageRequest.of(0, 12), 24));

        mockMvc.perform(get("/api/productos/catalogo")
                        .param("page", "0")
                        .param("size", "12")
                        .principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Teclado"))
                .andExpect(jsonPath("$.totalElements").value(24))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

}
