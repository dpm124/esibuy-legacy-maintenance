
package esibuy.identidad.controller;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.BajaVendedorService;
import esibuy.identidad.service.SesionService;
import esibuy.security.acceso.ConfiguracionSeguridad;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@WebMvcTest(BajaVendedorController.class)
@Import({
        ConfiguracionSeguridad.class,
        BajaVendedorSeguridadTest.ConfiguracionSeguridadPruebas.class
})
class BajaVendedorSeguridadTest {

    private static final String RUTA =
            "/api/vendedores/mi-cuenta";

    private static final String USUARIO_ID =
            "507f1f77bcf86cd799439011";

    private static final String TOKEN = "token-prueba";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private BajaVendedorService bajaVendedorService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    private void prepararSesion(
            RolUsuario rol, EstadoUsuario estado) {

        Sesion sesion = new Sesion(
                USUARIO_ID,
                "hash-prueba",
                Instant.now(),
                Instant.now().plusSeconds(3600));

        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setRol(rol);
        usuario.setEstado(estado);

        when(sesionService.buscarSesionVigente(TOKEN))
                .thenReturn(Optional.of(sesion));

        when(usuarioRepository.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));
    }

    @Test
    void debeRechazarPeticionSinToken() throws Exception {
        mvc.perform(delete(RUTA))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(bajaVendedorService);
    }

    @Test
    void debeRechazarTokenInvalido() throws Exception {
        mvc.perform(delete(RUTA)
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer token-invalido"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(bajaVendedorService);
    }

    @Test
    void debeRechazarCliente() throws Exception {
        prepararSesion(RolUsuario.CLIENTE, EstadoUsuario.ACTIVO);

        mvc.perform(delete(RUTA)
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(bajaVendedorService);
    }

    @Test
    void debeRechazarAdministrador() throws Exception {
        prepararSesion(RolUsuario.ADMIN, EstadoUsuario.ACTIVO);

        mvc.perform(delete(RUTA)
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(bajaVendedorService);
    }

    @Test
    void debeRechazarVendedorInactivo() throws Exception {
        prepararSesion(RolUsuario.VENDEDOR, EstadoUsuario.INACTIVO);

        mvc.perform(delete(RUTA)
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + TOKEN))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(bajaVendedorService);
    }

    @Test
    void debePermitirBajaDelVendedorActivo() throws Exception {
        prepararSesion(RolUsuario.VENDEDOR, EstadoUsuario.ACTIVO);

        mvc.perform(delete(RUTA)
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + TOKEN))
                .andExpect(status().isNoContent());

        verify(bajaVendedorService).darDeBaja(USUARIO_ID);
    }

    @Test
    void debeDevolverConflictoPorPedidosPendientes()
            throws Exception {

        prepararSesion(RolUsuario.VENDEDOR, EstadoUsuario.ACTIVO);

        doThrow(new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Existen pedidos pendientes de gestionar"))
                .when(bajaVendedorService)
                .darDeBaja(USUARIO_ID);

        mvc.perform(delete(RUTA)
                .header(HttpHeaders.AUTHORIZATION,
                        "Bearer " + TOKEN))
                .andExpect(status().isConflict());

        verify(bajaVendedorService).darDeBaja(USUARIO_ID);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ConfiguracionSeguridadPruebas {
    }
}
