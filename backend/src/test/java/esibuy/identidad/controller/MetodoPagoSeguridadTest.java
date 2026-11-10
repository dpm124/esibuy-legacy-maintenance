package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.MetodoPagoPeticion;
import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.MetodoPagoService;
import esibuy.identidad.service.SesionService;

/**
 * HU-10, HU-11, HU-13 y HU-14 con la seguridad real (mismo patrón que DireccionSeguridadTest): solo un CLIENTE con
 * sesión vigente puede consultar métodos de pago, ver los tipos disponibles, añadir, modificar y eliminar, y siempre
 * en su cuenta.
 *
 * {@code @SpringBootTest} arranca la aplicación completa, con ConfiguracionSeguridad y el filtro de sesiones.
 * Lo único falso son las sesiones, los usuarios y el servicio de métodos de pago (@MockitoBean).
 */
@SpringBootTest
@AutoConfigureMockMvc
class MetodoPagoSeguridadTest {

    private static final String URL_METODOS_PAGO = "/api/metodos-pago";
    private static final String URL_TIPOS = "/api/metodos-pago/tipos";
    /** HU-11: un Bizum, como lo envía el formulario. */
    private static final String BIZUM_VALIDO = """
            { "codigoTipo": "BIZUM", "telefono": "612 345 678" }
            """;
    private static final String TOKEN_CLIENTE = "token-cliente";
    private static final String TOKEN_VENDEDOR = "token-vendedor";
    private static final String TOKEN_ADMIN = "token-admin";
    private static final String ID_CLIENTE = "cliente-1";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MetodoPagoService metodoPagoService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    /**
     * Prepara una sesión vigente para cada rol. Cualquier otro token se trata como sesión inexistente.
     */
    @BeforeEach
    void preparar() {
        when(sesionService.buscarSesionVigente(anyString())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_CLIENTE, ID_CLIENTE, RolUsuario.CLIENTE);
        sesionVigente(TOKEN_VENDEDOR, "vendedor-1", RolUsuario.VENDEDOR);
        sesionVigente(TOKEN_ADMIN, "admin-1", RolUsuario.ADMIN);
        when(metodoPagoService.listarMetodosPagoDelCliente(ID_CLIENTE)).thenReturn(List.of());
    }

    /**
     * Simula que el token pertenece a una sesión vigente de un usuario ACTIVO con ese rol.
     *
     * @param token     token que se enviará en la cabecera Authorization
     * @param usuarioId id del usuario de la sesión
     * @param rol       rol del usuario
     */
    private void sesionVigente(String token, String usuarioId, RolUsuario rol) {
        Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(new Usuario(usuarioId, "Nombre",
                "Apellidos", usuarioId + "@esibuy.com", rol, EstadoUsuario.ACTIVO, Instant.now())));
    }

    /**
     * @param token token de la sesión
     * @return valor de la cabecera Authorization con ese token
     */
    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    @DisplayName("Sin sesión, consultar métodos de pago devuelve 401")
    void sinSesionDevuelve401() throws Exception {
        mockMvc.perform(get(URL_METODOS_PAGO))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("Un cliente con sesión consulta sus propios métodos de pago")
    void unClienteConsultaSusMetodosDePago() throws Exception {
        mockMvc.perform(get(URL_METODOS_PAGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk());

        // El id sale de la sesión, no de la petición: así nadie puede ver los métodos de otro
        verify(metodoPagoService).listarMetodosPagoDelCliente(ID_CLIENTE);
    }

    @Test
    @DisplayName("Un vendedor no tiene métodos de pago: 403")
    void unVendedorRecibe403() throws Exception {
        mockMvc.perform(get(URL_METODOS_PAGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("Un administrador no tiene métodos de pago: 403")
    void unAdministradorRecibe403() throws Exception {
        mockMvc.perform(get(URL_METODOS_PAGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(metodoPagoService);
    }

    // ---- HU-11: tipos disponibles y añadir método de pago ----

    @Test
    @DisplayName("HU-11: sin sesión no se pueden ver los tipos disponibles: 401")
    void tiposSinSesionDevuelve401() throws Exception {
        mockMvc.perform(get(URL_TIPOS))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-11: un cliente con sesión ve los tipos disponibles: 200")
    void unClienteVeLosTiposDisponibles() throws Exception {
        when(metodoPagoService.listarTiposDisponibles()).thenReturn(List.of());

        mockMvc.perform(get(URL_TIPOS).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk());

        verify(metodoPagoService).listarTiposDisponibles();
    }

    @Test
    @DisplayName("HU-11: un vendedor no puede ver los tipos para añadir métodos de pago: 403")
    void unVendedorNoVeLosTipos() throws Exception {
        mockMvc.perform(get(URL_TIPOS).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-11: sin sesión no se puede añadir un método de pago: 401")
    void anadirSinSesionDevuelve401() throws Exception {
        mockMvc.perform(post(URL_METODOS_PAGO).contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-11: un cliente añade el método de pago a su propia cuenta: 201")
    void unClienteAnadeUnMetodoASuCuenta() throws Exception {
        when(metodoPagoService.crearMetodoPago(eq(ID_CLIENTE), any(MetodoPagoPeticion.class))).thenReturn(
                new MetodoPagoRespuesta("m1", "BIZUM", "Bizum", "BIZUM", "/imagenes/metodos-pago/bizum.png",
                        null, "••• ••• 678", null));

        mockMvc.perform(post(URL_METODOS_PAGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isCreated());

        // Se guarda con el id de la sesión del cliente, nunca con uno que venga en la petición
        verify(metodoPagoService).crearMetodoPago(eq(ID_CLIENTE), any(MetodoPagoPeticion.class));
    }

    @Test
    @DisplayName("HU-11: un vendedor no puede añadir métodos de pago: 403")
    void unVendedorNoPuedeAnadirMetodos() throws Exception {
        mockMvc.perform(post(URL_METODOS_PAGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-11: un administrador no puede añadir métodos de pago: 403")
    void unAdministradorNoPuedeAnadirMetodos() throws Exception {
        mockMvc.perform(post(URL_METODOS_PAGO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                        .contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(metodoPagoService);
    }

    // ---- HU-13: modificar (PUT) y HU-14: eliminar (DELETE) ----

    @Test
    @DisplayName("HU-13/14: sin sesión no se puede modificar ni eliminar un método de pago: 401")
    void modificarYEliminarSinSesionDevuelven401() throws Exception {
        mockMvc.perform(put(URL_METODOS_PAGO + "/m1").contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete(URL_METODOS_PAGO + "/m1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(metodoPagoService);
    }

    @Test
    @DisplayName("HU-13: un cliente modifica un método buscándolo en su propia cuenta: 200")
    void unClienteModificaUnMetodoDeSuCuenta() throws Exception {
        when(metodoPagoService.modificarMetodoPago(eq(ID_CLIENTE), eq("m1"), any(MetodoPagoPeticion.class)))
                .thenReturn(new MetodoPagoRespuesta("m1", "BIZUM", "Bizum", "BIZUM", "/imagenes/metodos-pago/bizum.png",
                        null, "••• ••• 678", null));

        mockMvc.perform(put(URL_METODOS_PAGO + "/m1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isOk());

        // El cliente sale de la sesión: aunque alguien conozca el id de un método ajeno, se busca en los suyos
        verify(metodoPagoService).modificarMetodoPago(eq(ID_CLIENTE), eq("m1"), any(MetodoPagoPeticion.class));
    }

    @Test
    @DisplayName("HU-14: un cliente elimina un método de su propia cuenta: 204")
    void unClienteEliminaUnMetodoDeSuCuenta() throws Exception {
        mockMvc.perform(delete(URL_METODOS_PAGO + "/m1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isNoContent());

        verify(metodoPagoService).eliminarMetodoPago(ID_CLIENTE, "m1");
    }

    @Test
    @DisplayName("HU-13/14: un vendedor o un administrador no pueden modificar ni eliminar métodos de pago: 403")
    void vendedorYAdministradorNoPuedenModificarNiEliminar() throws Exception {
        mockMvc.perform(put(URL_METODOS_PAGO + "/m1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .contentType(MediaType.APPLICATION_JSON).content(BIZUM_VALIDO))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(URL_METODOS_PAGO + "/m1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(metodoPagoService);
    }
}
