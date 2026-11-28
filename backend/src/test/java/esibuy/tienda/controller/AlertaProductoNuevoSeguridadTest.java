package esibuy.tienda.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.security.acceso.ConfiguracionSeguridad;
import esibuy.tienda.service.AlertaProductoNuevoService;
import esibuy.tienda.service.AlertaTiempoRealService;

@WebMvcTest(AlertaProductoNuevoController.class)
@Import({
        ConfiguracionSeguridad.class,
        AlertaProductoNuevoSeguridadTest.ConfiguracionSeguridadPruebas.class
})
class AlertaProductoNuevoSeguridadTest {

    private static final String RUTA = "/api/alertas";
    private static final String USUARIO_ID = "507f1f77bcf86cd799439011";
    private static final String TOKEN = "token-prueba";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AlertaProductoNuevoService alertaService;

    @MockitoBean
    private AlertaTiempoRealService alertaTiempoRealService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    private void prepararSesion(RolUsuario rol) {
        Sesion sesion = new Sesion(USUARIO_ID, "hash-prueba", Instant.now(), Instant.now().plusSeconds(3600));

        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setRol(rol);
        usuario.setEstado(EstadoUsuario.ACTIVO);

        when(sesionService.buscarSesionVigente(TOKEN)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));
    }

    @Test
    void debeRechazarPeticionesSinSesion() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(put(RUTA + "/a1/leida")).andExpect(status().isUnauthorized());
        mvc.perform(delete(RUTA + "/a1")).andExpect(status().isUnauthorized());
        mvc.perform(delete(RUTA)).andExpect(status().isUnauthorized());

        verifyNoInteractions(alertaService);
    }

    @Test
    void debeRechazarAVendedorYAdministrador() throws Exception {
        for (RolUsuario rol : List.of(RolUsuario.VENDEDOR, RolUsuario.ADMIN)) {
            prepararSesion(rol);

            mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isForbidden());
            mvc.perform(put(RUTA + "/a1/leida").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isForbidden());
            mvc.perform(delete(RUTA + "/a1").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isForbidden());
            mvc.perform(delete(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isForbidden());
        }

        verifyNoInteractions(alertaService);
    }

    @Test
    void debePermitirAlClienteConsultarSusAlertas() throws Exception {
        prepararSesion(RolUsuario.CLIENTE);
        when(alertaService.listarAlertas(USUARIO_ID)).thenReturn(List.of());

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(alertaService).listarAlertas(USUARIO_ID);
    }

    @Test
    void debePermitirAlClienteMarcarUnaAlertaComoLeida() throws Exception {
        prepararSesion(RolUsuario.CLIENTE);

        mvc.perform(put(RUTA + "/a1/leida").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isNoContent());

        verify(alertaService).marcarLeida(USUARIO_ID, "a1");
    }

    @Test
    void debePermitirAlClienteEliminarUnaAlerta() throws Exception {
        prepararSesion(RolUsuario.CLIENTE);

        mvc.perform(delete(RUTA + "/a1").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isNoContent());

        verify(alertaService).eliminarAlerta(USUARIO_ID, "a1");
    }

    @Test
    void debePermitirAlClienteEliminarTodasLasAlertas() throws Exception {
        prepararSesion(RolUsuario.CLIENTE);

        mvc.perform(delete(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isNoContent());

        verify(alertaService).eliminarTodasAlertas(USUARIO_ID);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ConfiguracionSeguridadPruebas {
    }
}