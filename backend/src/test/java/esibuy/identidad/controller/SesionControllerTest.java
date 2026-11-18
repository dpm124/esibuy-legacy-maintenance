package esibuy.identidad.controller;

import esibuy.identidad.service.SesionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;

import esibuy.identidad.model.Sesion;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import esibuy.identidad.model.RolUsuario;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@WebMvcTest(controllers = SesionController.class)
// Spring Security se prueba aparte: aquí solo interesa el controlador, así que se desactivan los filtros de seguridad
@AutoConfigureMockMvc(addFilters = false)
class SesionControllerTest {

    private static final String URL_CERRAR = "/api/sesiones/cerrar";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SesionService sesionService;

    @Test
    void cerrarSesionConTokenBearerLlamaAlServicioYDevuelve204() throws Exception {
        mockMvc.perform(post(URL_CERRAR).header(HttpHeaders.AUTHORIZATION, "Bearer abc123"))
                .andExpect(status().isNoContent());

        verify(sesionService).cerrarSesion("abc123");
    }

    @Test
    void cerrarSesionSinCabeceraDevuelve204SinLlamarAlServicio() throws Exception {
        mockMvc.perform(post(URL_CERRAR))
                .andExpect(status().isNoContent());

        verify(sesionService, never()).cerrarSesion(anyString());
    }


    @Test
    void consultarSesionVigenteDevuelve200() throws Exception {
        Sesion sesion = new Sesion(
                "usuario123",
                "hash-token",
                Instant.now(),
                Instant.now().plusSeconds(3600));

        when(sesionService.buscarSesionVigente("abc123"))
                .thenReturn(Optional.of(sesion));

        mockMvc.perform(get("/api/sesiones/actual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer abc123"))
                .andExpect(status().isOk());

        verify(sesionService).buscarSesionVigente("abc123");
    }

    @Test
    void consultarSesionVigenteDevuelveElRolRealDelUsuario() throws Exception {
            Sesion sesion = new Sesion(
                            "usuario123",
                            "hash-token",
                            Instant.now(),
                            Instant.now().plusSeconds(3600));

            when(sesionService.buscarSesionVigente("abc123"))
                            .thenReturn(Optional.of(sesion));
            when(sesionService.buscarRol("usuario123"))
                            .thenReturn(RolUsuario.CLIENTE);

            mockMvc.perform(get("/api/sesiones/actual")
                            .header(HttpHeaders.AUTHORIZATION, "Bearer abc123"))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.rol").value("CLIENTE"));
    }

    @Test
    void consultarSesionCaducadaDevuelve401() throws Exception {
        when(sesionService.buscarSesionVigente("abc123"))
                .thenReturn(Optional.empty());

        mockMvc.perform(get("/api/sesiones/actual")
                .header(HttpHeaders.AUTHORIZATION, "Bearer abc123"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void consultarSesionSinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/sesiones/actual"))
                .andExpect(status().isUnauthorized());

        verify(sesionService, never())
                .buscarSesionVigente(anyString());
    }

}
