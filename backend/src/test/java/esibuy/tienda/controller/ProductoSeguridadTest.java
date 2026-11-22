package esibuy.tienda.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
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
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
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
import esibuy.tienda.service.ProductoService;

@WebMvcTest(ProductoController.class)
@Import({
        ConfiguracionSeguridad.class,
        ProductoSeguridadTest.ConfiguracionSeguridadPruebas.class
})
class ProductoSeguridadTest {

    private static final String VENDEDOR_ID = "507f1f77bcf86cd799439011";
    private static final String TOKEN = "token-prueba";
    private static final String PRODUCTO_ID = "507f1f77bcf86cd799439012";

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private ProductoService productoService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @Test
    void debeRechazarAClienteYAdministradorEnEndpointsDeGestion() throws Exception {
        for (RolUsuario rol : List.of(RolUsuario.CLIENTE, RolUsuario.ADMIN)) {
            prepararSesion(rol);

            mvc.perform(multipart("/api/productos")
                            .file(new MockMultipartFile("datos", "", MediaType.APPLICATION_JSON_VALUE, "{}".getBytes()))
                            .file(new MockMultipartFile("imagen", "producto.png", MediaType.IMAGE_PNG_VALUE,
                                    new byte[] {1}))
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
                    .andExpect(status().isForbidden());

            mvc.perform(put("/api/productos/mis-productos/{id}", PRODUCTO_ID)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isForbidden());
        }

        verifyNoInteractions(productoService);
    }

    private void prepararSesion(RolUsuario rol) {
        Sesion sesion = new Sesion(VENDEDOR_ID, "hash-prueba", Instant.now(), Instant.now().plusSeconds(3600));
        Usuario usuario = new Usuario();
        usuario.setId(VENDEDOR_ID);
        usuario.setRol(rol);
        usuario.setEstado(EstadoUsuario.ACTIVO);

        when(sesionService.buscarSesionVigente(TOKEN)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(VENDEDOR_ID)).thenReturn(Optional.of(usuario));
    }

    @TestConfiguration(proxyBeanMethods = false)
    @EnableWebSecurity
    static class ConfiguracionSeguridadPruebas {
    }
}
