package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.ModificarPerfilVendedorPeticion;
import esibuy.identidad.dto.PerfilVendedorDto;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.PerfilVendedorService;
import esibuy.identidad.service.SesionService;
import esibuy.security.acceso.ConfiguracionSeguridad;

@WebMvcTest(PerfilVendedorController.class)
@Import({
        ConfiguracionSeguridad.class,
        PerfilVendedorSeguridadTest.ConfiguracionSeguridadPruebas.class
})
class PerfilVendedorSeguridadTest {

    private static final String RUTA = "/api/vendedores/mi-cuenta";
    private static final String USUARIO_ID = "507f1f77bcf86cd799439011";
    private static final String TOKEN = "token-prueba";
    private static final String CUERPO = """
            {"nombre":"Marta","apellidos":"Ruiz","nombreComercial":"Tienda Marta",
             "categoriaId":"cat-1","dni":"12345678Z","telefono":"612345678"}
            """;

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private PerfilVendedorService perfilVendedorService;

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

    private static PerfilVendedorDto perfil() {
        return new PerfilVendedorDto("Marta", "Ruiz", "marta@esibuy.com", "Tienda Marta", "cat-1",
                "12345678Z", "612345678", null, null);
    }

    @Test
    void debeRechazarPeticionesSinSesion() throws Exception {
        mvc.perform(get(RUTA)).andExpect(status().isUnauthorized());
        mvc.perform(put(RUTA).contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(perfilVendedorService);
    }

    @Test
    void debeRechazarCliente() throws Exception {
        prepararSesion(RolUsuario.CLIENTE);

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
        mvc.perform(put(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilVendedorService);
    }

    @Test
    void debeRechazarAdministrador() throws Exception {
        prepararSesion(RolUsuario.ADMIN);

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isForbidden());
        mvc.perform(put(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilVendedorService);
    }

    @Test
    void debePermitirAlVendedorConsultarSuPerfil() throws Exception {
        prepararSesion(RolUsuario.VENDEDOR);
        when(perfilVendedorService.obtenerPerfil(USUARIO_ID)).thenReturn(perfil());

        mvc.perform(get(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(perfilVendedorService).obtenerPerfil(USUARIO_ID);
    }

    @Test
    void debePermitirAlVendedorModificarSuPerfil() throws Exception {
        prepararSesion(RolUsuario.VENDEDOR);
        when(perfilVendedorService.modificarPerfil(
                org.mockito.ArgumentMatchers.eq(USUARIO_ID), any(ModificarPerfilVendedorPeticion.class)))
                .thenReturn(perfil());

        mvc.perform(put(RUTA).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                        .contentType(MediaType.APPLICATION_JSON).content(CUERPO))
                .andExpect(status().isOk());

        verify(perfilVendedorService).modificarPerfil(
                org.mockito.ArgumentMatchers.eq(USUARIO_ID), any(ModificarPerfilVendedorPeticion.class));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ConfiguracionSeguridadPruebas {
    }
}