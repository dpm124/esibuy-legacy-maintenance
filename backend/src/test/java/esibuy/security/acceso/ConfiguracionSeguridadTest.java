package esibuy.security.acceso;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.mockito.ArgumentMatchers.any;

import esibuy.tienda.dto.FiltroCatalogoDto;
import esibuy.tienda.service.BusquedaCatalogoService;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.tienda.dto.ProductoCatalogoDto;
import esibuy.tienda.dto.ProductoModificarDto;
import esibuy.tienda.dto.ProductoVendedorDetalleDto;
import esibuy.tienda.dto.ValoracionRespuestaDto;
import esibuy.tienda.service.CategoriaService;
import esibuy.tienda.service.ProductoService;
import esibuy.tienda.service.ValoracionService;

/**
 * Seguridad de la API (RBAC) con la configuración real: quién puede entrar a
 * las categorías (HU-26)
 * según el token de su sesión, y que tras cerrar sesión (HU-07) el token deja
 * de servir.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ConfiguracionSeguridadTest {

    private static final String URL_CATEGORIAS = "/api/categorias";
    private static final String URL_CATALOGO = "/api/productos/catalogo";
    private static final String URL_DETALLE_VENDEDOR = "/api/productos/mis-productos/producto-1";
    private static final String TOKEN_ADMIN = "token-admin";
    private static final String TOKEN_CLIENTE = "token-cliente";
    private static final String TOKEN_VENDEDOR = "token-vendedor";
    private static final String TOKEN_BLOQUEADO = "token-bloqueado";
    private static final String URL_VALORACION = "/api/productos/catalogo/producto-1/valoracion";
    private static final String CUERPO_VALORACION = "{\"puntuacion\":4}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoriaService categoriaService;

    @MockitoBean
    private ProductoService productoService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private ValoracionService valoracionService;

    @MockitoBean
    private BusquedaCatalogoService busquedaCatalogoService;

    @BeforeEach
    void preparar() {
        when(categoriaService.listarCategorias()).thenReturn(List.of());
        when(categoriaService.listarOpciones()).thenReturn(List.of());
        when(sesionService.buscarSesionVigente(anyString())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_ADMIN, "admin-1", RolUsuario.ADMIN, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_CLIENTE, "cliente-1", RolUsuario.CLIENTE, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_VENDEDOR, "vendedor-1", RolUsuario.VENDEDOR, EstadoUsuario.ACTIVO);
        sesionVigente(TOKEN_BLOQUEADO, "admin-2", RolUsuario.ADMIN, EstadoUsuario.BLOQUEADO);
    }

    private void sesionVigente(String token, String usuarioId, RolUsuario rol, EstadoUsuario estado) {
        Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(
                new Usuario(usuarioId, "Nombre", "Apellidos", usuarioId + "@esibuy.com", rol, estado, Instant.now())));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void sinSesionLaGestionDeCategoriasDevuelve401() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unAdministradorConSesionVigentePuedeVerLasCategorias() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isOk());
    }

    @Test
    void unClienteNoPuedeGestionarCategorias() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void trasCerrarSesionElTokenYaNoSirve() throws Exception {
        // HU-07: una sesión cerrada ya no es "vigente", así que el token se trata como
        // si no existiera
        mockMvc.perform(get(URL_CATEGORIAS).header(HttpHeaders.AUTHORIZATION, bearer("token-de-sesion-cerrada")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unUsuarioBloqueadoPierdeElAccesoAunqueTuvieraSesion() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_BLOQUEADO)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laListaDeCategoriasDelRegistroEsPublica() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS + "/publicas"))
                .andExpect(status().isOk());
    }

    /**
     * Qué: Comprueba que un cliente autenticado puede consultar el catálogo.
     * Para qué: Verificar que el endpoint permite el rol autorizado.
     * Cómo: Envía una sesión de cliente y comprueba el estado y los datos de
     * respuesta.
     */
    @Test
    void unClienteConSesionVigentePuedeConsultarElCatalogo() throws Exception {
        when(productoService.obtenerCatalogo(
                org.mockito.ArgumentMatchers.eq("cliente-1"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(
                        new ProductoCatalogoDto("producto-1", "Auriculares", null, "/imagenes/auriculares.jpg")),
                        PageRequest.of(0, 12), 1));

        mockMvc.perform(get(URL_CATALOGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].nombre").value("Auriculares"))
                .andExpect(jsonPath("$.content[0].stock").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    /**
     * Qué: Comprueba que un vendedor no puede consultar el catálogo de clientes.
     * Para qué: Evitar el acceso a una operación reservada al rol CLIENTE.
     * Cómo: Envía una sesión de vendedor y verifica que la API responde 403.
     */
    @Test
    void unVendedorNoPuedeConsultarElCatalogoDeClientes() throws Exception {
        mockMvc.perform(get(URL_CATALOGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());
    }

    /**
     * Qué: Comprueba que el catálogo no es accesible sin autenticación.
     * Para qué: Impedir consultas anónimas a productos del cliente.
     * Cómo: Solicita el endpoint sin token y verifica que la API responde 401.
     */
    @Test
    void elCatalogoNoSePuedeConsultarSinSesion() throws Exception {
        mockMvc.perform(get(URL_CATALOGO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unVendedorConSesionVigentePuedeConsultarElDetalleDeSusProductos() throws Exception {
        when(productoService.obtenerDetalleVendedor("vendedor-1", "producto-1"))
                .thenReturn(new ProductoVendedorDetalleDto(
                        "producto-1", "Teclado", null, null, null, List.of("Informática"),
                        List.of("abcdef0123456789abcdef01"), 5, true, false, null, null, null));

        mockMvc.perform(get(URL_DETALLE_VENDEDOR)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Teclado"))
                .andExpect(jsonPath("$.stock").value(5));
    }

    @Test
    void unClienteNoPuedeConsultarElDetalleReservadoAlVendedor() throws Exception {
        mockMvc.perform(get(URL_DETALLE_VENDEDOR)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isForbidden());
    }

    @Test
    void unVendedorConSesionVigentePuedeModificarSuProducto() throws Exception {
        when(productoService.modificarProducto(
                org.mockito.ArgumentMatchers.any(ProductoModificarDto.class),
                org.mockito.ArgumentMatchers.eq("vendedor-1"),
                org.mockito.ArgumentMatchers.eq("producto-1")))
                .thenReturn(new ProductoVendedorDetalleDto(
                        "producto-1", "Teclado", null, null, null, List.of("Informática"),
                        List.of("abcdef0123456789abcdef01"), 5, true, false, null, null, null));

        mockMvc.perform(put(URL_DETALLE_VENDEDOR)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Teclado",
                          "precio": 10,
                          "stock": 5,
                          "disponible": true,
                          "categorias": ["abcdef0123456789abcdef01"],
                          "soloPremium": false
                        }
                        """))
                .andExpect(status().isOk());
    }

    @Test
    void unClienteNoPuedeModificarUnProducto() throws Exception {
        mockMvc.perform(put(URL_DETALLE_VENDEDOR)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Teclado",
                          "precio": 10,
                          "stock": 5,
                          "disponible": true,
                          "categorias": ["abcdef0123456789abcdef01"]
                        }
                        """))
                .andExpect(status().isForbidden());
    }

    @Test
    void unUsuarioSinSesionNoPuedeModificarUnProducto() throws Exception {
        mockMvc.perform(put(URL_DETALLE_VENDEDOR)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Teclado",
                          "precio": 10,
                          "stock": 5,
                          "disponible": true,
                          "categorias": ["abcdef0123456789abcdef01"]
                        }
                        """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void elDetalleDeVendedorNoSePuedeConsultarSinSesion() throws Exception {
        mockMvc.perform(get(URL_DETALLE_VENDEDOR))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unClienteConSesionVigentePuedeValorarUnProducto() throws Exception {
        when(valoracionService.valorarProducto("cliente-1", "producto-1", 4))
                .thenReturn(new ValoracionRespuestaDto("producto-1", 4, Instant.now()));

        mockMvc.perform(post(URL_VALORACION)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(CUERPO_VALORACION))
                .andExpect(status().isCreated());
    }

    @Test
    void unVendedorNoPuedeValorarProductos() throws Exception {
        mockMvc.perform(post(URL_VALORACION)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(CUERPO_VALORACION))
                .andExpect(status().isForbidden());
    }

    @Test
    void unAdministradorNoPuedeValorarProductos() throws Exception {
        mockMvc.perform(post(URL_VALORACION)
                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(CUERPO_VALORACION))
                .andExpect(status().isForbidden());
    }

    @Test
    void sinSesionNoSePuedeValorarNiConsultarValoraciones() throws Exception {
        mockMvc.perform(post(URL_VALORACION)
                .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                .content(CUERPO_VALORACION))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get(URL_VALORACION)).andExpect(status().isUnauthorized());
    }


        @Test
        void unClientePuedeBuscarEnElCatalogo() throws Exception {
        when(busquedaCatalogoService.buscar(
                org.mockito.ArgumentMatchers.eq("cliente-1"),
                any(FiltroCatalogoDto.class),
                any(Pageable.class)))
                .thenReturn(Page.empty());

        mockMvc.perform(get("/api/productos/catalogo/buscar")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.totalElements").value(0));
        }

        @Test
        void unVendedorNoPuedeBuscarEnElCatalogo() throws Exception {
        mockMvc.perform(get("/api/productos/catalogo/buscar")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());
        }

        @Test
        void unAdministradorNoPuedeBuscarEnElCatalogo() throws Exception {
        mockMvc.perform(get("/api/productos/catalogo/buscar")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());
        }

        @Test
        void buscarEnElCatalogoSinSesionDevuelve401() throws Exception {
        mockMvc.perform(get("/api/productos/catalogo/buscar"))
                .andExpect(status().isUnauthorized());
        }


        @Test
        void unaRutaNoAutorizadaExplicitamenteDevuelve403() throws Exception {
        mockMvc.perform(get("/api/ruta-no-definida")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());
        }

        @Test
        void unVendedorNoPuedeAccederALosPedidosDelCliente() throws Exception {
        mockMvc.perform(get("/api/pedidos")
                        .header(HttpHeaders.AUTHORIZATION,
                                bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());
        }


}
