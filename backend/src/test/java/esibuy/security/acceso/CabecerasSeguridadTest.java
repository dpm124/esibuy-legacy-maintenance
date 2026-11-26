package esibuy.security.acceso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.tienda.service.CategoriaService;

/**
 * HDU 399 / Tarea 403: con la configuración real de seguridad, la API envía HSTS (solo por HTTPS) y la política CSP,
 * y el acceso con sesión sigue funcionando igual por HTTPS.
 */
@SpringBootTest(properties = "esibuy.seguridad.hsts-max-age=600")
@AutoConfigureMockMvc
class CabecerasSeguridadTest {

    private static final String URL_CATEGORIAS = "/api/categorias";
    private static final String TOKEN_ADMIN = "token-admin";
    private static final String HSTS = "Strict-Transport-Security";
    private static final String CSP = "Content-Security-Policy";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CategoriaService categoriaService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @BeforeEach
    void preparar() {
        when(categoriaService.listarCategorias()).thenReturn(List.of());
        when(sesionService.buscarSesionVigente(anyString())).thenReturn(Optional.empty());
        Sesion sesion = new Sesion("admin-1", "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(TOKEN_ADMIN)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById("admin-1")).thenReturn(Optional.of(new Usuario(
                "admin-1", "Nombre", "Apellidos", "admin@esibuy.com", RolUsuario.ADMIN, EstadoUsuario.ACTIVO,
                Instant.now())));
    }

    @Test
    void porHttpsLaApiEnviaHstsConLaDuracionConfiguradaYParaLosSubdominios() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).secure(true))
                .andExpect(header().string(HSTS, containsString("max-age=600")))
                .andExpect(header().string(HSTS, containsString("includeSubDomains")));
    }

    @Test
    void porHttpNoSeEnviaHstsPorqueElNavegadorLoIgnoraraYPodriaConfundir() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).secure(false))
                .andExpect(header().doesNotExist(HSTS));
    }

    @Test
    void laApiNoDejaCargarNadaDeNingunOrigenNiIncrustarseEnOtraPagina() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).secure(true))
                .andExpect(header().string(CSP, ConfiguracionSeguridad.POLITICA_CSP_API))
                .andExpect(header().string(CSP, startsWith("default-src 'none'")))
                .andExpect(header().string(CSP, containsString("frame-ancestors 'none'")));
    }

    @Test
    void laPoliticaCspNuncaPermiteScriptsEnLineaNiEval() {
        assertThat(ConfiguracionSeguridad.POLITICA_CSP_API)
                .doesNotContain("unsafe-inline")
                .doesNotContain("unsafe-eval")
                .doesNotContain("*");
    }

    @Test
    void sinSesionPorHttpsRespondeLoMismoQueAntes401ConLasCabecerasPuestas() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).secure(true))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists(HSTS))
                .andExpect(header().exists(CSP));
    }

    @Test
    void conSesionVigentePorHttpsLaApiResponde200ConLasCabecerasPuestas() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).secure(true).header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN_ADMIN))
                .andExpect(status().isOk())
                .andExpect(header().exists(HSTS))
                .andExpect(header().exists(CSP));
    }

    @Test
    void conUnTokenInventadoPorHttpsSigueDando401() throws Exception {
        mockMvc.perform(get(URL_CATEGORIAS).secure(true).header(HttpHeaders.AUTHORIZATION, "Bearer token-inventado"))
                .andExpect(status().isUnauthorized());
    }
}
