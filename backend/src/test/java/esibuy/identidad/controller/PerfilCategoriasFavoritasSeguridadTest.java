package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;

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

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.PerfilService;
import esibuy.identidad.service.SesionService;

/**
 * HDU 48.1: Pruebas de seguridad (RBAC) para el guardado de categorías favoritas.
 * Verifica que exclusivamente el rol CLIENTE tenga acceso a PUT y PATCH /api/perfil/categorias-favoritas,
 * devolviendo 403 Forbidden a vendedores y administradores.
 */
@SpringBootTest(properties = {
        "ESIBUY_SMTP_HOST=smtp.gmail.com",
        "ESIBUY_SMTP_USERNAME=test@esibuy.com",
        "ESIBUY_SMTP_PASSWORD=testpassword"
})
@AutoConfigureMockMvc
class PerfilCategoriasFavoritasSeguridadTest {

    private static final String URL_CATEGORIAS_FAVORITAS = "/api/perfil/categorias-favoritas";
    private static final String TOKEN_CLIENTE = "token-cliente-test";
    private static final String TOKEN_VENDEDOR = "token-vendedor-test";
    private static final String TOKEN_ADMIN = "token-admin-test";
    private static final String ID_CLIENTE = "cliente-test-1";

    private static final String CUERPO_CATEGORIAS_VALIDO = """
            {
              "categoriasFavoritas": ["cat-informatica", "cat-hogar"]
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PerfilService perfilService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @BeforeEach
    void preparar() {
        when(sesionService.buscarSesionVigente(anyString())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_CLIENTE, ID_CLIENTE, RolUsuario.CLIENTE);
        sesionVigente(TOKEN_VENDEDOR, "vendedor-1", RolUsuario.VENDEDOR);
        sesionVigente(TOKEN_ADMIN, "admin-1", RolUsuario.ADMIN);

        when(perfilService.actualizarCategoriasFavoritas(eq(ID_CLIENTE), any()))
                .thenReturn(Set.of("cat-informatica", "cat-hogar"));
        when(perfilService.obtenerCategoriasFavoritas(eq(ID_CLIENTE)))
                .thenReturn(Set.of("cat-informatica", "cat-hogar"));
        when(perfilService.eliminarCategoriaFavorita(eq(ID_CLIENTE), eq("cat-hogar")))
                .thenReturn(Set.of("cat-informatica"));
    }

    private void sesionVigente(String token, String usuarioId, RolUsuario rol) {
        Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(new Usuario(usuarioId, "Nombre",
                "Apellidos", usuarioId + "@esibuy.com", rol, EstadoUsuario.ACTIVO, Instant.now())));
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Un cliente autenticado puede actualizar categorías favoritas por PUT (200 OK)")
    void clientePuedeActualizarCategoriasPut_devuelve200() throws Exception {
        mockMvc.perform(put(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isOk());

        verify(perfilService).actualizarCategoriasFavoritas(eq(ID_CLIENTE), any());
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Un cliente autenticado puede actualizar categorías favoritas por PATCH (200 OK)")
    void clientePuedeActualizarCategoriasPatch_devuelve200() throws Exception {
        mockMvc.perform(patch(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isOk());

        verify(perfilService).actualizarCategoriasFavoritas(eq(ID_CLIENTE), any());
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Un vendedor es bloqueado al intentar hacer PUT en categorías favoritas (403 Forbidden)")
    void vendedorBloqueadoPut_devuelve403() throws Exception {
        mockMvc.perform(put(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Un vendedor es bloqueado al intentar hacer PATCH en categorías favoritas (403 Forbidden)")
    void vendedorBloqueadoPatch_devuelve403() throws Exception {
        mockMvc.perform(patch(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Un administrador es bloqueado al intentar hacer PUT en categorías favoritas (403 Forbidden)")
    void adminBloqueadoPut_devuelve403() throws Exception {
        mockMvc.perform(put(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Un administrador es bloqueado al intentar hacer PATCH en categorías favoritas (403 Forbidden)")
    void adminBloqueadoPatch_devuelve403() throws Exception {
        mockMvc.perform(patch(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.1 RBAC: Petición sin autenticación devuelve 401 Unauthorized")
    void sinSesionDevuelve401() throws Exception {
        mockMvc.perform(put(URL_CATEGORIAS_FAVORITAS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(CUERPO_CATEGORIAS_VALIDO))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 288 RBAC: Un cliente autenticado puede consultar sus categorías favoritas por GET (200 OK)")
    void clientePuedeConsultarCategoriasGet_devuelve200() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk());

        verify(perfilService).obtenerCategoriasFavoritas(eq(ID_CLIENTE));
    }

    @Test
    @DisplayName("HDU 288 RBAC: Un vendedor es bloqueado al intentar hacer GET en categorías favoritas (403 Forbidden)")
    void vendedorBloqueadoGet_devuelve403() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 288 RBAC: Un administrador es bloqueado al intentar hacer GET en categorías favoritas (403 Forbidden)")
    void adminBloqueadoGet_devuelve403() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS_FAVORITAS)
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 288 RBAC: Petición GET sin autenticación devuelve 401 Unauthorized")
    void sinSesionGetDevuelve401() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS_FAVORITAS))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.3 RBAC: Un cliente autenticado puede eliminar una categoría favorita por DELETE (200 OK)")
    void clientePuedeEliminarCategoriaDelete_devuelve200() throws Exception {
        mockMvc.perform(delete(URL_CATEGORIAS_FAVORITAS + "/cat-hogar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk());

        verify(perfilService).eliminarCategoriaFavorita(eq(ID_CLIENTE), eq("cat-hogar"));
    }

    @Test
    @DisplayName("HDU 48.3 RBAC: Un vendedor es bloqueado al intentar hacer DELETE en categorías favoritas (403 Forbidden)")
    void vendedorBloqueadoDelete_devuelve403() throws Exception {
        mockMvc.perform(delete(URL_CATEGORIAS_FAVORITAS + "/cat-hogar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.3 RBAC: Un administrador es bloqueado al intentar hacer DELETE en categorías favoritas (403 Forbidden)")
    void adminBloqueadoDelete_devuelve403() throws Exception {
        mockMvc.perform(delete(URL_CATEGORIAS_FAVORITAS + "/cat-hogar")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(perfilService);
    }

    @Test
    @DisplayName("HDU 48.3 RBAC: Petición DELETE sin autenticación devuelve 401 Unauthorized")
    void sinSesionDeleteDevuelve401() throws Exception {
        mockMvc.perform(delete(URL_CATEGORIAS_FAVORITAS + "/cat-hogar"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(perfilService);
    }
}
