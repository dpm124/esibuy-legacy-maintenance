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

import esibuy.exception.ManejadorGlobalExcepciones;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.security.acceso.ConfiguracionSeguridad;
import esibuy.tienda.dto.EstadisticaProductoDto;
import esibuy.tienda.dto.ProductoValoradoDto;
import esibuy.tienda.dto.VendedorValoradoDto;
import esibuy.tienda.service.EstadisticasService;

@WebMvcTest(EstadisticasAdminController.class)
@Import({
        ConfiguracionSeguridad.class,
        ManejadorGlobalExcepciones.class,
        EstadisticasAdminSeguridadTest.ConfiguracionSeguridadPruebas.class
})
class EstadisticasAdminSeguridadTest {

    private static final String RUTA = "/api/admin/estadisticas/productos/mas-vendidos";
    private static final String RUTA_MEJOR_VALORADOS = "/api/admin/estadisticas/productos/mejor-valorados";
    private static final String RUTA_VENDEDORES_MEJOR_VALORADOS =
            "/api/admin/estadisticas/vendedores/mejor-valorados";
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
    void sinSesionDevuelve403YNoConsultaEstadisticas() throws Exception {
        for (String ruta : List.of(RUTA, RUTA_MEJOR_VALORADOS, RUTA_VENDEDORES_MEJOR_VALORADOS)) {
            mvc.perform(get(ruta))
                    .andExpect(status().isForbidden());
        }

        verifyNoInteractions(estadisticasService);
    }

    @Test
    void clienteYVendedorReciben403SinConsultarEstadisticas() throws Exception {
        for (RolUsuario rol : List.of(RolUsuario.CLIENTE, RolUsuario.VENDEDOR)) {
            prepararSesion(rol);

            for (String ruta : List.of(RUTA, RUTA_MEJOR_VALORADOS, RUTA_VENDEDORES_MEJOR_VALORADOS)) {
                mvc.perform(get(ruta)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                        .andExpect(status().isForbidden());
            }
        }

        verifyNoInteractions(estadisticasService);
    }

    @Test
    void administradorPuedeConsultarElRankingGlobal() throws Exception {
        prepararSesion(RolUsuario.ADMIN);
        when(estadisticasService.obtenerMasVendidosGlobales()).thenReturn(List.of(
                new EstadisticaProductoDto("producto-1", "Teclado", null, 4, 5996)));

        mvc.perform(get(RUTA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Teclado"))
                .andExpect(jsonPath("$[0].unidadesVendidas").value(4));

        verify(estadisticasService).obtenerMasVendidosGlobales();
    }

    @Test
    void administradorPuedeConsultarElRankingGlobalDeMejorValorados() throws Exception {
        prepararSesion(RolUsuario.ADMIN);
        when(estadisticasService.obtenerMejorValoradosGlobales()).thenReturn(List.of(
                new ProductoValoradoDto("producto-1", "Teclado", null, 4.7, 3)));

        mvc.perform(get(RUTA_MEJOR_VALORADOS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombre").value("Teclado"))
                .andExpect(jsonPath("$[0].media").value(4.7))
                .andExpect(jsonPath("$[0].total").value(3));

        verify(estadisticasService).obtenerMejorValoradosGlobales();
    }

    @Test
    void administradorPuedeConsultarElRankingGlobalDeVendedoresMejorValorados() throws Exception {
        prepararSesion(RolUsuario.ADMIN);
        when(estadisticasService.obtenerVendedoresMejorValoradosGlobales()).thenReturn(List.of(
                new VendedorValoradoDto("vendedor-1", "Tienda", 4.8, 12)));

        mvc.perform(get(RUTA_VENDEDORES_MEJOR_VALORADOS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nombreComercial").value("Tienda"))
                .andExpect(jsonPath("$[0].media").value(4.8))
                .andExpect(jsonPath("$[0].total").value(12));

        verify(estadisticasService).obtenerVendedoresMejorValoradosGlobales();
    }

    @Test
    void erroresInternosDevuelvenUnMensajeGenericoSinDetallesDeMongo() throws Exception {
        prepararSesion(RolUsuario.ADMIN);
        when(estadisticasService.obtenerMasVendidosGlobales())
                .thenThrow(new IllegalStateException("detalle interno de MongoDB"));

        mvc.perform(get(RUTA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje")
                        .value("Ha ocurrido un error interno al procesar la solicitud"));
    }

    @Test
    void errorEnRankingDeMejorValoradosDevuelveMensajeGenerico() throws Exception {
        prepararSesion(RolUsuario.ADMIN);
        when(estadisticasService.obtenerMejorValoradosGlobales())
                .thenThrow(new IllegalStateException("detalle interno de MongoDB"));

        mvc.perform(get(RUTA_MEJOR_VALORADOS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje")
                        .value("Ha ocurrido un error interno al procesar la solicitud"));
    }

    @Test
    void errorEnRankingDeVendedoresDevuelveMensajeGenerico() throws Exception {
        prepararSesion(RolUsuario.ADMIN);
        when(estadisticasService.obtenerVendedoresMejorValoradosGlobales())
                .thenThrow(new IllegalStateException("detalle interno de MongoDB"));

        mvc.perform(get(RUTA_VENDEDORES_MEJOR_VALORADOS)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.mensaje")
                        .value("Ha ocurrido un error interno al procesar la solicitud"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ConfiguracionSeguridadPruebas {
    }
}
