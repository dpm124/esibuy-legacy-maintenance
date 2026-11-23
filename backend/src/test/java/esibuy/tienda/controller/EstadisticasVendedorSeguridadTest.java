package esibuy.tienda.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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
import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.service.EstadisticasService;

@WebMvcTest(EstadisticasVendedorController.class)
@Import({
        ConfiguracionSeguridad.class,
        EstadisticasVendedorSeguridadTest.ConfiguracionSeguridadPruebas.class
})
class EstadisticasVendedorSeguridadTest {

    private static final String RUTA = "/api/vendedor/estadisticas/productos";
    private static final String USUARIO_ID = "507f1f77bcf86cd799439011";
    private static final String TOKEN = "token-prueba";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private EstadisticasService estadisticasService;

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
    void sinSesionDevuelve401() throws Exception {
        mvc.perform(get(RUTA + "/mas-vendidos"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(estadisticasService);
    }

    @Test
    void clienteRecibe403YNoConsultaEstadisticas() throws Exception {
        prepararSesion(RolUsuario.CLIENTE);

        mvc.perform(get(RUTA + "/mas-vendidos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(estadisticasService);
    }

    @Test
    void administradorRecibe403YNoConsultaEstadisticas() throws Exception {
        prepararSesion(RolUsuario.ADMIN);

        mvc.perform(get(RUTA + "/menos-vendidos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isForbidden());

        verifyNoInteractions(estadisticasService);
    }

    @Test
    void vendedorAutenticadoConsultaAmbosRankingsConElIdDeSuSesion() throws Exception {
        prepararSesion(RolUsuario.VENDEDOR);
        EstadisticaProductoDto estadistica = new EstadisticaProductoDto(
                "producto-1", "Teclado", null, 4, 5996);
        when(estadisticasService.obtenerMasVendidos(USUARIO_ID)).thenReturn(List.of(estadistica));
        when(estadisticasService.obtenerMenosVendidos(USUARIO_ID)).thenReturn(List.of(estadistica));

        mvc.perform(get(RUTA + "/mas-vendidos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].importeTotalCentimos").value(5996));
        mvc.perform(get(RUTA + "/menos-vendidos")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk());

        verify(estadisticasService).obtenerMasVendidos(USUARIO_ID);
        verify(estadisticasService).obtenerMenosVendidos(USUARIO_ID);
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ConfiguracionSeguridadPruebas {
    }
}
