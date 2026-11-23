package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.ActualizarFactorDto;
import esibuy.identidad.dto.ActualizarSeguridadDto;
import esibuy.identidad.dto.ConfiguracionSeguridadDto;
import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.service.PerfilService;

@WebMvcTest(controllers = PerfilController.class)
// Spring Security se prueba aparte: aquí solo interesa el controlador, así que
// se desactivan los filtros de seguridad
@AutoConfigureMockMvc(addFilters = false)
class PerfilControllerTest {

    private static final String URL_PERFIL = "/api/perfil";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PerfilService perfilService;

    private static PerfilClienteDto perfil(TipoCliente tipo) {
        return new PerfilClienteDto("Laura", "García", "laura@esibuy.com", "12345678Z", "612345678",
                LocalDate.of(1998, 5, 14), tipo, "/imagenes/usuarios/default-avatar-user.jpg", Instant.now());
    }

    @Test
    void obtenerPerfilUsaElIdDeLaSesion() throws Exception {
        when(perfilService.obtenerPerfil("cliente-1")).thenReturn(perfil(TipoCliente.NORMAL));

        mockMvc.perform(get(URL_PERFIL).principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("laura@esibuy.com"))
                .andExpect(jsonPath("$.tipoCliente").value("NORMAL"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void modificarPerfilValidoDevuelveElPerfilActualizado() throws Exception {
        when(perfilService.modificarPerfil(eq("cliente-1"), any(ModificarPerfilPeticion.class)))
                .thenReturn(perfil(TipoCliente.NORMAL));

        mockMvc.perform(put(URL_PERFIL).principal(() -> "cliente-1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "dni": "12345678Z",
                          "telefono": "612345678",
                          "fechaNacimiento": "1998-05-14",
                          "tipoCliente": "NORMAL"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoCliente").value("NORMAL"));
    }

    @Test
    void modificarPerfilDirectoAPremiumDevuelve403Forbidden() throws Exception {
        when(perfilService.modificarPerfil(eq("cliente-1"), any(ModificarPerfilPeticion.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No está autorizado a modificar directamente el estado Premium. Debe completar el proceso de alta oficial."));

        mockMvc.perform(put(URL_PERFIL).principal(() -> "cliente-1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "dni": "12345678Z",
                          "telefono": "612345678",
                          "fechaNacimiento": "1998-05-14",
                          "tipoCliente": "PREMIUM"
                        }
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.estado").value(403))
                .andExpect(jsonPath("$.mensaje").value(
                        "No está autorizado a modificar directamente el estado Premium. Debe completar el proceso de alta oficial."));
    }

    @Test
    void modificarPerfilPatchDirectoAPremiumDevuelve403Forbidden() throws Exception {
        when(perfilService.modificarPerfil(eq("cliente-1"), any(ModificarPerfilPeticion.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "No está autorizado a modificar directamente el estado Premium. Debe completar el proceso de alta oficial."));

        mockMvc.perform(patch(URL_PERFIL).principal(() -> "cliente-1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "dni": "12345678Z",
                          "telefono": "612345678",
                          "fechaNacimiento": "1998-05-14",
                          "tipoCliente": "PREMIUM"
                        }
                        """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.estado").value(403))
                .andExpect(jsonPath("$.mensaje").value(
                        "No está autorizado a modificar directamente el estado Premium. Debe completar el proceso de alta oficial."));
    }

    @Test
    void modificarPerfilPatchValidoDevuelveElPerfilActualizado() throws Exception {
        when(perfilService.modificarPerfil(eq("cliente-1"), any(ModificarPerfilPeticion.class)))
                .thenReturn(perfil(TipoCliente.NORMAL));

        mockMvc.perform(patch(URL_PERFIL).principal(() -> "cliente-1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "dni": "12345678Z",
                          "telefono": "612345678",
                          "fechaNacimiento": "1998-05-14"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Laura"));
    }

    @Test
    void suscribirPremiumAltaOficialDevuelveOk() throws Exception {
        when(perfilService.suscribirPremium("cliente-1")).thenReturn(perfil(TipoCliente.PREMIUM));

        mockMvc.perform(post(URL_PERFIL + "/suscripcion").principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipoCliente").value("PREMIUM"));
    }

    @Test
    void modificarPerfilDeUnMenorDevuelve400() throws Exception {
        String nacimientoReciente = LocalDate.now().minusYears(10).toString();

        mockMvc.perform(put(URL_PERFIL).principal(() -> "cliente-1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "dni": "12345678Z",
                          "telefono": "612345678",
                          "fechaNacimiento": "%s",
                          "tipoCliente": "NORMAL"
                        }
                        """.formatted(nacimientoReciente)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensaje").value("El cliente debe ser mayor de edad"));

        verifyNoInteractions(perfilService);
    }

    @Test
    void modificarPerfilSinTipoClienteDevuelveOk() throws Exception {
        when(perfilService.modificarPerfil(eq("cliente-1"), any(ModificarPerfilPeticion.class)))
                .thenReturn(perfil(TipoCliente.NORMAL));

        mockMvc.perform(put(URL_PERFIL).principal(() -> "cliente-1").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "nombre": "Laura",
                          "apellidos": "García",
                          "dni": "12345678Z",
                          "telefono": "612345678",
                          "fechaNacimiento": "1998-05-14"
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Laura"));
    }

    @Test
    void obtenerCategoriasFavoritas_devuelveOk() throws Exception {
        when(perfilService.obtenerCategoriasFavoritas("cliente-1"))
                .thenReturn(Set.of("cat-1", "cat-2"));

        mockMvc.perform(get("/api/perfil/categorias-favoritas")
                .principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void eliminarCategoriaFavorita_devuelveOk() throws Exception {
        when(perfilService.eliminarCategoriaFavorita("cliente-1", "cat-1"))
                .thenReturn(Set.of("cat-2"));

        mockMvc.perform(delete("/api/perfil/categorias-favoritas/cat-1")
                .principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0]").value("cat-2"));
    }

    @Test
    void actualizarCategoriasFavoritasPut_devuelveOk() throws Exception {
        when(perfilService.actualizarCategoriasFavoritas(eq("cliente-1"), any()))
                .thenReturn(Set.of("cat-1", "cat-2"));

        mockMvc.perform(put("/api/perfil/categorias-favoritas")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "categoriasFavoritas": ["cat-1", "cat-2"]
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void actualizarCategoriasFavoritasPatch_devuelveOk() throws Exception {
        when(perfilService.actualizarCategoriasFavoritas(eq("cliente-1"), any()))
                .thenReturn(Set.of("cat-1"));

        mockMvc.perform(patch("/api/perfil/categorias-favoritas")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "categoriasFavoritas": ["cat-1"]
                        }
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void obtenerConfiguracionSeguridad_devuelveEstadoFactores() throws Exception {
        when(perfilService.obtenerConfiguracionSeguridad("cliente-1"))
                .thenReturn(new ConfiguracionSeguridadDto(true, false, true));

        mockMvc.perform(get("/api/perfil/seguridad")
                .principal(() -> "cliente-1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundoFactorHabilitado").value(true))
                .andExpect(jsonPath("$.tercerFactorHabilitado").value(false))
                .andExpect(jsonPath("$.totpConfigurado").value(true));
    }

    @Test
    void conmutarSegundoFactorPatch_devuelveNuevoEstado() throws Exception {
        when(perfilService.conmutarSegundoFactor("cliente-1", true))
                .thenReturn(new ConfiguracionSeguridadDto(true, false, true));

        mockMvc.perform(patch("/api/perfil/seguridad/2fa")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"activo": true}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundoFactorHabilitado").value(true));
    }

    @Test
    void conmutarSegundoFactorPut_devuelveNuevoEstado() throws Exception {
        when(perfilService.conmutarSegundoFactor("cliente-1", false))
                .thenReturn(new ConfiguracionSeguridadDto(false, false, true));

        mockMvc.perform(put("/api/perfil/seguridad/2fa")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"activo": false}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundoFactorHabilitado").value(false));
    }

    @Test
    void conmutarTercerFactorPatch_devuelveNuevoEstado() throws Exception {
        when(perfilService.conmutarTercerFactor("cliente-1", true))
                .thenReturn(new ConfiguracionSeguridadDto(false, true, false));

        mockMvc.perform(patch("/api/perfil/seguridad/3fa")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"activo": true}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tercerFactorHabilitado").value(true));
    }

    @Test
    void conmutarTercerFactorPut_devuelveNuevoEstado() throws Exception {
        when(perfilService.conmutarTercerFactor("cliente-1", false))
                .thenReturn(new ConfiguracionSeguridadDto(false, false, false));

        mockMvc.perform(put("/api/perfil/seguridad/3fa")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"activo": false}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tercerFactorHabilitado").value(false));
    }

    @Test
    void actualizarConfiguracionSeguridadPatch_devuelveEstadoActualizado() throws Exception {
        when(perfilService.actualizarConfiguracionSeguridad(eq("cliente-1"), any(ActualizarSeguridadDto.class)))
                .thenReturn(new ConfiguracionSeguridadDto(true, true, true));

        mockMvc.perform(patch("/api/perfil/seguridad")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"segundoFactorHabilitado": true, "tercerFactorHabilitado": true}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundoFactorHabilitado").value(true))
                .andExpect(jsonPath("$.tercerFactorHabilitado").value(true));
    }

    @Test
    void actualizarConfiguracionSeguridadPut_devuelveEstadoActualizado() throws Exception {
        when(perfilService.actualizarConfiguracionSeguridad(eq("cliente-1"), any(ActualizarSeguridadDto.class)))
                .thenReturn(new ConfiguracionSeguridadDto(false, false, true));

        mockMvc.perform(put("/api/perfil/seguridad")
                .principal(() -> "cliente-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"segundoFactorHabilitado": false, "tercerFactorHabilitado": false}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segundoFactorHabilitado").value(false))
                .andExpect(jsonPath("$.tercerFactorHabilitado").value(false));
    }
}
