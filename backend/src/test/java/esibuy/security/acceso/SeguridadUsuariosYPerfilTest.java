package esibuy.security.acceso;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import esibuy.identidad.dto.CrearAdministradorPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.AdministradorService;
import esibuy.identidad.service.EdicionUsuarioService;
import esibuy.identidad.service.PerfilService;
import esibuy.identidad.service.SesionService;
import esibuy.identidad.service.UsuarioService;
import esibuy.exception.ReglaUsuarioException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import esibuy.tienda.service.ProductoAdminService;

/**
 * RBAC de las rutas del bloque "Usuarios y administración" con la configuración
 * real de seguridad:
 * /api/perfil solo para CLIENTE y la gestión de usuarios (crear, editar, dar de
 * baja) solo para ADMIN.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SeguridadUsuariosYPerfilTest {

        private static final String URL_PERFIL = "/api/perfil";
        private static final String URL_ADMINISTRADORES = "/api/usuarios/administradores";
        private static final String URL_USUARIO = "/api/usuarios/usuario-9";
        private static final String TOKEN_ADMIN = "token-admin";
        private static final String TOKEN_CLIENTE = "token-cliente";
        private static final String TOKEN_VENDEDOR = "token-vendedor";
        private static final String CUERPO_ADMIN = """
                        {"nombre":"Ana","apellidos":"Pérez","email":"ana@esibuy.com","password":"ClaveSegura1!"}
                        """;
        private static final String CUERPO_EDICION = """
                        {"nombre":"Ana","apellidos":"Pérez","email":"ana@esibuy.com"}
                        """;
        private static final String CUERPO_PERFIL = """
                        {"nombre":"Laura","apellidos":"García","dni":"12345678Z","telefono":"612345678",
                         "fechaNacimiento":"1998-05-14","tipoCliente":"NORMAL"}
                        """;

        @Autowired
        private MockMvc mockMvc;

        @MockitoBean
        private PerfilService perfilService;

        @MockitoBean
        private AdministradorService administradorService;

        @MockitoBean
        private EdicionUsuarioService edicionUsuarioService;

        @MockitoBean
        private UsuarioService usuarioService;

        @MockitoBean
        private SesionService sesionService;

        @MockitoBean
        private UsuarioRepository usuarioRepository;

        @MockitoBean
        private ProductoAdminService productoAdminService;

        @BeforeEach
        void preparar() {
                when(sesionService.buscarSesionVigente(anyString())).thenReturn(Optional.empty());
                sesionVigente(TOKEN_ADMIN, "admin-1", RolUsuario.ADMIN);
                sesionVigente(TOKEN_CLIENTE, "cliente-1", RolUsuario.CLIENTE);
                sesionVigente(TOKEN_VENDEDOR, "vendedor-1", RolUsuario.VENDEDOR);
                when(perfilService.obtenerPerfil("cliente-1")).thenReturn(new PerfilClienteDto("Laura", "García",
                                "laura@esibuy.com", "12345678Z", "612345678", LocalDate.of(1998, 5, 14),
                                TipoCliente.NORMAL, null,
                                Instant.now()));
                when(administradorService.crearAdministrador(any(CrearAdministradorPeticion.class)))
                                .thenReturn(new UsuarioResumenDto("a-1", "Ana", "Pérez", "ana@esibuy.com", "ADMIN",
                                                "ACTIVO",
                                                Instant.now()));
        }

        private void sesionVigente(String token, String usuarioId, RolUsuario rol) {
                Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
                when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
                when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(
                                new Usuario(usuarioId, "Nombre", "Apellidos", usuarioId + "@esibuy.com", rol,
                                                EstadoUsuario.ACTIVO,
                                                Instant.now())));
        }

        private static String bearer(String token) {
                return "Bearer " + token;
        }

        @Test
        void elPerfilSinSesionDevuelve401() throws Exception {
                mockMvc.perform(get(URL_PERFIL)).andExpect(status().isUnauthorized());
        }

        @Test
        void unClienteConSesionPuedeVerSuPerfil() throws Exception {
                mockMvc.perform(get(URL_PERFIL).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                                .andExpect(status().isOk());
        }

        @Test
        void unAdministradorNoPuedeUsarElPerfilDeCliente() throws Exception {
                mockMvc.perform(get(URL_PERFIL).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                                .andExpect(status().isForbidden());
        }

        @Test
        void unVendedorNoPuedeModificarUnPerfilDeCliente() throws Exception {
                mockMvc.perform(put(URL_PERFIL).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                                .contentType(MediaType.APPLICATION_JSON).content(CUERPO_PERFIL))
                                .andExpect(status().isForbidden());
        }

        @Test
        void unAdministradorPuedeCrearOtroAdministrador() throws Exception {
                mockMvc.perform(post(URL_ADMINISTRADORES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                                .contentType(MediaType.APPLICATION_JSON).content(CUERPO_ADMIN))
                                .andExpect(status().isCreated());
        }

        @Test
        void unClienteNoPuedeCrearAdministradores() throws Exception {
                mockMvc.perform(post(URL_ADMINISTRADORES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                                .contentType(MediaType.APPLICATION_JSON).content(CUERPO_ADMIN))
                                .andExpect(status().isForbidden());
        }

        @Test
        void sinSesionNoSePuedeCrearUnAdministrador() throws Exception {
                mockMvc.perform(post(URL_ADMINISTRADORES).contentType(MediaType.APPLICATION_JSON).content(CUERPO_ADMIN))
                                .andExpect(status().isUnauthorized());
        }

        @Test
        void unAdministradorPuedeDarDeBajaAOtro() throws Exception {
                mockMvc.perform(delete(URL_ADMINISTRADORES + "/admin-2")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                                .andExpect(status().isNoContent());
        }

        @Test
        void unVendedorNoPuedeDarDeBajaAdministradores() throws Exception {
                mockMvc.perform(delete(URL_ADMINISTRADORES + "/admin-2")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                                .andExpect(status().isForbidden());
        }

        @Test
        void unClienteNoPuedeConsultarNiEditarUsuarios() throws Exception {
                mockMvc.perform(get(URL_USUARIO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                                .andExpect(status().isForbidden());
                mockMvc.perform(put(URL_USUARIO).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                                .contentType(MediaType.APPLICATION_JSON).content(CUERPO_EDICION))
                                .andExpect(status().isForbidden());
        }

        @Test
        void sinSesionNoSePuedeEditarUnUsuario() throws Exception {
                mockMvc.perform(put(URL_USUARIO).contentType(MediaType.APPLICATION_JSON).content(CUERPO_EDICION))
                                .andExpect(status().isUnauthorized());
        }


        @Test
        void unAdministradorNoPuedeAutobloquearseAunqueFalsifiqueElCorreo() throws Exception {
        when(usuarioService.cambiarEstado("admin-1", "admin-1", "BLOQUEADO"))
                .thenThrow(new ReglaUsuarioException("Un administrador no puede bloquearse a sí mismo"));

        mockMvc.perform(patch("/api/usuarios/admin-1/estado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                        .header("X-Rol-Solicitante", "ADMIN")
                        .header("X-Email-Solicitante", "otro.usuario@esibuy.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"BLOQUEADO\"}"))
                .andExpect(status().isConflict());

        verify(usuarioService).cambiarEstado("admin-1", "admin-1", "BLOQUEADO");
        }


        @Test
        void unAdministradorPuedeListarUsuariosSinCabecerasAdicionales()
                throws Exception {

        when(usuarioService.obtenerTodos(isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of(), PageRequest.of(0, 12), 0));

        mockMvc.perform(get("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isOk());

        verify(usuarioService).obtenerTodos(isNull(), isNull(), isNull(), any(Pageable.class));
        }

        @Test
        void unClienteNoPuedeListarUsuariosAunqueFalsifiqueElRol()
                throws Exception {

        mockMvc.perform(get("/api/usuarios")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .header("X-Rol-Solicitante", "ADMIN"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(usuarioService);
        }

        @Test
        void unVendedorNoPuedeCambiarEstadosAunqueFalsifiqueElRol()
                throws Exception {

        mockMvc.perform(patch("/api/usuarios/cliente-1/estado")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .header("X-Rol-Solicitante", "ADMIN")
                        .header("X-Email-Solicitante", "admin@esibuy.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estado\":\"BLOQUEADO\"}"))
                .andExpect(status().isForbidden());

        verify(usuarioRepository, never())
                .actualizarEstado(anyString(), anyString());
        }

        @Test
        void unAdministradorPuedeConsultarProductosSinCabeceraDeRol()
                throws Exception {

        when(productoAdminService.obtenerProductos(
                isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(java.util.List.of(), PageRequest.of(0, 12), 0));

        mockMvc.perform(get("/api/admin/productos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isOk());

        verify(productoAdminService).obtenerProductos(
                isNull(), isNull(), isNull(), isNull(), any(Pageable.class));
        }

        @Test
        void unClienteNoPuedeConsultarProductosAdminAunqueFalsifiqueRol()
                throws Exception {

        mockMvc.perform(get("/api/admin/productos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .header("X-Rol-Solicitante", "ADMIN"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productoAdminService);
        }

        @Test
        void unVendedorNoPuedeConsultarProductosAdminAunqueFalsifiqueRol()
                throws Exception {

        mockMvc.perform(get("/api/admin/productos")
                        .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .header("X-Rol-Solicitante", "ADMIN"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(productoAdminService);
        }

        @Test
        void unClientePuedeConsultarSuConfiguracionDeSeguridad() throws Exception {
                mockMvc.perform(get("/api/perfil/seguridad")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                        .andExpect(status().isOk());
        }

        @Test
        void unAdministradorNoPuedeConsultarSeguridadDeCliente() throws Exception {
                mockMvc.perform(get("/api/perfil/seguridad")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                        .andExpect(status().isForbidden());
        }

        @Test
        void unVendedorNoPuedeManipular2FaDeCliente() throws Exception {
                mockMvc.perform(patch("/api/perfil/seguridad/2fa")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"activo\": true}"))
                        .andExpect(status().isForbidden());
        }

        @Test
        void unVendedorNoPuedeManipular3FaDeCliente() throws Exception {
                mockMvc.perform(patch("/api/perfil/seguridad/3fa")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"activo\": true}"))
                        .andExpect(status().isForbidden());
        }

        @Test
        void unAdministradorNoPuedeManipular2FaDeCliente() throws Exception {
                mockMvc.perform(patch("/api/perfil/seguridad/2fa")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"activo\": false}"))
                        .andExpect(status().isForbidden());
        }

        @Test
        void unClientePuedeConmutarSu2Fa() throws Exception {
                mockMvc.perform(patch("/api/perfil/seguridad/2fa")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"activo\": true}"))
                        .andExpect(status().isOk());
        }

        @Test
        void unClientePuedeConmutarSu3Fa() throws Exception {
                mockMvc.perform(patch("/api/perfil/seguridad/3fa")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"activo\": true}"))
                        .andExpect(status().isOk());
        }

        @Test
        void peticionVaciaDevuelve400EnSeguridad() throws Exception {
                mockMvc.perform(patch("/api/perfil/seguridad/2fa")
                                .header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                        .andExpect(status().isBadRequest());
        }

        @Test
        void sinSesionDevuelve401EnSeguridad() throws Exception {
                mockMvc.perform(get("/api/perfil/seguridad"))
                        .andExpect(status().isUnauthorized());
        }
}
