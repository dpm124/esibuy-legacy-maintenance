package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.CrearAdministradorPeticion;
import esibuy.identidad.dto.EdicionUsuarioPeticion;
import esibuy.identidad.dto.UsuarioDetalleDto;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.service.AdministradorService;
import esibuy.identidad.service.EdicionUsuarioService;

@WebMvcTest(controllers = GestionUsuarioController.class)
// Spring Security se prueba aparte: aquí solo interesa el controlador, así que
// se desactivan los filtros de seguridad
@AutoConfigureMockMvc(addFilters = false)
class GestionUsuarioControllerTest {

        private static final String URL_ADMINISTRADORES = "/api/usuarios/administradores";
        private static final String CUERPO_ADMIN_VALIDO = """
                        {
                          "nombre": "Ana",
                          "apellidos": "Pérez Ruiz",
                          "email": "ana@esibuy.com",
                          "password": "ClaveSegura1!",
                          "sede": "Ciudad Real"
                        }
                        """;
        private static final String CUERPO_EDICION_VALIDO = """
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "email": "laura@esibuy.com"
                        }
                        """;

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private AdministradorService administradorService;

        @MockitoBean
        private EdicionUsuarioService edicionUsuarioService;

        private static UsuarioDetalleDto detalle() {
                return new UsuarioDetalleDto("u-1", "ADMIN", "ACTIVO", "Laura", "García", "laura@esibuy.com",
                                null, null, null, null, null, null, "Ciudad Real");
        }

        @Test
        void crearAdministradorValidoDevuelve201() throws Exception {
                when(administradorService.crearAdministrador(any(CrearAdministradorPeticion.class)))
                                .thenReturn(new UsuarioResumenDto("a-1", "Ana", "Pérez Ruiz", "ana@esibuy.com", "ADMIN",
                                                "ACTIVO",
                                                Instant.now()));

                mockMvc.perform(post(URL_ADMINISTRADORES).contentType(MediaType.APPLICATION_JSON)
                                .content(CUERPO_ADMIN_VALIDO))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.rol").value("ADMIN"))
                                .andExpect(jsonPath("$.password").doesNotExist());
        }

        @Test
        void crearAdministradorSinContrasenaDevuelve400SinLlamarAlServicio() throws Exception {
                mockMvc.perform(post(URL_ADMINISTRADORES).contentType(MediaType.APPLICATION_JSON)
                                .content("{\"nombre\":\"Ana\",\"apellidos\":\"Pérez\",\"email\":\"ana@esibuy.com\"}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.mensaje").value("La contraseña es obligatoria"));

                verifyNoInteractions(administradorService);
        }

        @Test
        void darDeBajaUsaElIdDeLaSesionComoSolicitante() throws Exception {
                mockMvc.perform(delete(URL_ADMINISTRADORES + "/admin-2").principal(() -> "admin-1"))
                                .andExpect(status().isNoContent());

                verify(administradorService).darDeBaja("admin-2", "admin-1");
        }

        @Test
        void obtenerDetalleDevuelve200() throws Exception {
                when(edicionUsuarioService.obtenerDetalle("u-1")).thenReturn(detalle());

                mockMvc.perform(get("/api/usuarios/u-1"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.sede").value("Ciudad Real"));
        }

        @Test
        void actualizarUsuarioValidoDevuelve200() throws Exception {
                when(edicionUsuarioService.actualizar(org.mockito.ArgumentMatchers.eq("u-1"),
                                any(EdicionUsuarioPeticion.class))).thenReturn(detalle());

                mockMvc.perform(put("/api/usuarios/u-1").contentType(MediaType.APPLICATION_JSON)
                                .content(CUERPO_EDICION_VALIDO))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.email").value("laura@esibuy.com"));
        }

        @Test
        void actualizarUsuarioConTelefonoInvalidoDevuelve400() throws Exception {
                mockMvc.perform(put("/api/usuarios/u-1").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"nombre\":\"L\",\"apellidos\":\"G\",\"email\":\"l@esibuy.com\",\"telefono\":\"12ab\"}"))
                                .andExpect(status().isBadRequest())
                                .andExpect(jsonPath("$.mensaje")
                                                .value("El teléfono debe contener exactamente 9 dígitos"));

                verifyNoInteractions(edicionUsuarioService);
        }
}
