
package esibuy.identidad.controller;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import esibuy.exception.ManejadorGlobalExcepciones;
import esibuy.identidad.mapper.UsuarioMapper;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.UsuarioService;

class UsuarioControllerTest {

    private static final String API_USUARIOS = "/api/usuarios";
    private static final String ID_ADMIN = "admin-1";
    private static final String ID_USUARIO = "usuario-2";
    private static final String API_ESTADO =
            "/api/usuarios/" + ID_USUARIO + "/estado";

    private static final String EMAIL_ADMIN = "admin@esibuy.com";
    private static final String EMAIL_USUARIO = "usuario@esibuy.com";

    private static final String BLOQUEADO = "BLOQUEADO";
    private static final String ACTIVO = "ACTIVO";

    private static final String PAYLOAD_BLOQUEADO =
            "{\"estado\":\"BLOQUEADO\"}";
    private static final String PAYLOAD_ACTIVO =
            "{\"estado\":\"ACTIVO\"}";

    private MockMvc mockMvc;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    @BeforeEach
    void prepararPrueba() {
        MockitoAnnotations.openMocks(this);

        UsuarioService servicio = new UsuarioService(
                usuarioRepository,
                new UsuarioMapper(),
                mongoTemplate);

        UsuarioController controlador = new UsuarioController(servicio);

        mockMvc = MockMvcBuilders.standaloneSetup(controlador)
                .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
                .setControllerAdvice(new ManejadorGlobalExcepciones())
                .build();
    }

    @Test
    void debeDevolverUsuariosSinCabecerasDeRol() throws Exception {
        Usuario usuario = crearUsuario(
                "usuario-1",
                "laura@esibuy.com",
                RolUsuario.ADMIN,
                EstadoUsuario.ACTIVO);

        when(mongoTemplate.count(org.mockito.ArgumentMatchers.any(Query.class), org.mockito.ArgumentMatchers.eq(Usuario.class)))
                .thenReturn(1L);
        when(mongoTemplate.find(org.mockito.ArgumentMatchers.any(Query.class), org.mockito.ArgumentMatchers.eq(Usuario.class)))
                .thenReturn(List.of(usuario));

        mockMvc.perform(get(API_USUARIOS)
                        .principal(() -> ID_ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.content[0].email")
                        .value("laura@esibuy.com"))
                .andExpect(jsonPath("$.content[0].rol").value("ADMIN"))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void debeBloquearUnUsuarioConIdentidadAutenticada()
            throws Exception {

        Usuario usuario = crearUsuario(
                ID_USUARIO,
                EMAIL_USUARIO,
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO);

        when(usuarioRepository.findById(ID_USUARIO))
                .thenReturn(Optional.of(usuario));
        when(usuarioRepository.countByEstado(EstadoUsuario.ACTIVO))
                .thenReturn(2L);
        when(usuarioRepository.actualizarEstado(ID_USUARIO, BLOQUEADO))
                .thenReturn(true);

        mockMvc.perform(patch(API_ESTADO)
                        .principal(() -> ID_ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_BLOQUEADO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value(BLOQUEADO));

        verify(usuarioRepository).actualizarEstado(ID_USUARIO, BLOQUEADO);
    }

    @Test
    void debeDesbloquearUnUsuarioConIdentidadAutenticada()
            throws Exception {

        Usuario usuario = crearUsuario(
                ID_USUARIO,
                EMAIL_USUARIO,
                RolUsuario.CLIENTE,
                EstadoUsuario.BLOQUEADO);

        when(usuarioRepository.findById(ID_USUARIO))
                .thenReturn(Optional.of(usuario));
        when(usuarioRepository.actualizarEstado(ID_USUARIO, ACTIVO))
                .thenReturn(true);

        mockMvc.perform(patch(API_ESTADO)
                        .principal(() -> ID_ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_ACTIVO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value(ACTIVO));
    }

    @Test
    void debeRechazarElAutobloqueoDelAdministrador()
            throws Exception {

        Usuario administrador = crearUsuario(
                ID_ADMIN,
                EMAIL_ADMIN,
                RolUsuario.ADMIN,
                EstadoUsuario.ACTIVO);

        when(usuarioRepository.findById(ID_ADMIN))
                .thenReturn(Optional.of(administrador));

        mockMvc.perform(patch("/api/usuarios/" + ID_ADMIN + "/estado")
                        .principal(() -> ID_ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_BLOQUEADO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje")
                        .value("Un administrador no puede bloquearse a sí mismo"));
    }

    @Test
    void debeRechazarElAutobloqueoAunqueSeFalsifiqueElCorreo()
            throws Exception {

        Usuario administrador = crearUsuario(
                ID_ADMIN,
                EMAIL_ADMIN,
                RolUsuario.ADMIN,
                EstadoUsuario.ACTIVO);

        when(usuarioRepository.findById(ID_ADMIN))
                .thenReturn(Optional.of(administrador));

        mockMvc.perform(patch("/api/usuarios/" + ID_ADMIN + "/estado")
                        .principal(() -> ID_ADMIN)
                        .header("X-Email-Solicitante", "otro@esibuy.com")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_BLOQUEADO))
                .andExpect(status().isConflict());
    }


        @Test
        void debePermitirBloquearClienteSinRestringirPorTotalDeUsuariosActivos()
                throws Exception {

        Usuario usuario = crearUsuario(
                ID_USUARIO,
                EMAIL_USUARIO,
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO);

        when(usuarioRepository.findById(ID_USUARIO))
                .thenReturn(Optional.of(usuario));

        when(usuarioRepository.actualizarEstado(ID_USUARIO, BLOQUEADO))
                .thenReturn(true);

        mockMvc.perform(patch(API_ESTADO)
                        .principal(() -> ID_ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_BLOQUEADO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado").value(BLOQUEADO));

        verify(usuarioRepository)
                .actualizarEstado(ID_USUARIO, BLOQUEADO);

        verify(usuarioRepository, never())
                .countByRolAndEstado(
                        RolUsuario.ADMIN, EstadoUsuario.ACTIVO);
        }



        @Test
        void debeRechazarElBloqueoDelUltimoAdministradorActivo()
                throws Exception {

        Usuario administrador = crearUsuario(
                ID_USUARIO,
                EMAIL_USUARIO,
                RolUsuario.ADMIN,
                EstadoUsuario.ACTIVO);

        when(usuarioRepository.findById(ID_USUARIO))
                .thenReturn(Optional.of(administrador));

        // Hay muchos usuarios activos, pero solo un ADMIN.
        when(usuarioRepository.countByEstado(EstadoUsuario.ACTIVO))
                .thenReturn(10L);

        when(usuarioRepository.countByRolAndEstado(
                RolUsuario.ADMIN, EstadoUsuario.ACTIVO))
                .thenReturn(1L);

        when(usuarioRepository.actualizarEstado(ID_USUARIO, BLOQUEADO))
                .thenReturn(true);

        mockMvc.perform(patch(API_ESTADO)
                        .principal(() -> ID_ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PAYLOAD_BLOQUEADO))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje")
                        .value("Debe quedar al menos un administrador activo"));

        verify(usuarioRepository, never())
                .actualizarEstado(ID_USUARIO, BLOQUEADO);
        }


    private Usuario crearUsuario(
            String id,
            String email,
            RolUsuario rol,
            EstadoUsuario estado) {

        return new Usuario(
                id,
                "Nombre",
                "Apellidos",
                email,
                rol,
                estado,
                Instant.now());
    }
}
