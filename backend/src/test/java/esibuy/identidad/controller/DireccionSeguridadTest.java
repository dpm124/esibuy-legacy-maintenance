package esibuy.identidad.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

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

import esibuy.identidad.dto.DireccionPeticion;
import esibuy.identidad.dto.DireccionRespuesta;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.DireccionService;
import esibuy.identidad.service.SesionService;

/**
 * HU-04, HU-05, HU-08 y HU-09 con la seguridad real (mismo patrón que ConfiguracionSeguridadTest): solo un CLIENTE
 * con sesión vigente puede consultar, añadir, modificar y eliminar direcciones, y siempre en su propia cuenta.
 *
 * {@code @SpringBootTest} arranca la aplicación completa, con ConfiguracionSeguridad y el filtro de sesiones.
 * Lo único falso son las sesiones, los usuarios y el servicio de direcciones (@MockitoBean),
 * para no depender de lo que haya en MongoDB.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DireccionSeguridadTest {

    private static final String URL_DIRECCIONES = "/api/direcciones";
    private static final String TOKEN_CLIENTE = "token-cliente";
    private static final String TOKEN_VENDEDOR = "token-vendedor";
    private static final String TOKEN_ADMIN = "token-admin";
    private static final String ID_CLIENTE = "cliente-1";
    /** Cuerpo JSON de una dirección válida para las pruebas del POST (HU-05). */
    private static final String DIRECCION_VALIDA = """
            { "calle": "Calle Toledo", "numero": "12", "pisoPuerta": null, "codigoPostal": "13001",
              "ciudad": "Ciudad Real", "provincia": "Ciudad Real" }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DireccionService direccionService;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    /**
     * Prepara una sesión vigente para cada rol. Cualquier otro token se trata como sesión inexistente.
     */
    @BeforeEach
    void preparar() {
        // Por defecto ningún token es válido; luego se da de alta uno por cada rol
        when(sesionService.buscarSesionVigente(anyString())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_CLIENTE, ID_CLIENTE, RolUsuario.CLIENTE);
        sesionVigente(TOKEN_VENDEDOR, "vendedor-1", RolUsuario.VENDEDOR);
        sesionVigente(TOKEN_ADMIN, "admin-1", RolUsuario.ADMIN);
        when(direccionService.listarDireccionesDelCliente(ID_CLIENTE)).thenReturn(List.of());
    }

    /**
     * Simula que el token pertenece a una sesión vigente de un usuario ACTIVO con ese rol.
     *
     * @param token     token que se enviará en la cabecera Authorization
     * @param usuarioId id del usuario de la sesión
     * @param rol       rol del usuario
     */
    private void sesionVigente(String token, String usuarioId, RolUsuario rol) {
        Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(new Usuario(usuarioId, "Nombre",
                "Apellidos", usuarioId + "@esibuy.com", rol, EstadoUsuario.ACTIVO, Instant.now())));
    }

    /**
     * @param token token de la sesión
     * @return valor de la cabecera Authorization con ese token
     */
    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    @DisplayName("Sin sesión, consultar direcciones devuelve 401")
    void sinSesionDevuelve401() throws Exception {
        // Petición sin cabecera Authorization: nadie ha iniciado sesión
        mockMvc.perform(get(URL_DIRECCIONES))
                .andExpect(status().isUnauthorized());

        // La petición se corta antes de llegar al servicio

        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("Un cliente con sesión consulta sus propias direcciones")
    void unClienteConsultaSusDirecciones() throws Exception {
        mockMvc.perform(get(URL_DIRECCIONES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isOk());

        // El id sale de la sesión, no de la petición: así nadie puede ver las direcciones de otro
        verify(direccionService).listarDireccionesDelCliente(ID_CLIENTE);
    }

    @Test
    @DisplayName("Un vendedor no tiene direcciones: 403")
    void unVendedorRecibe403() throws Exception {
        // Tiene sesión (no es 401), pero @PreAuthorize("hasRole('CLIENTE')") no le deja pasar
        mockMvc.perform(get(URL_DIRECCIONES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(direccionService);
    }

    // ---- HU-05: añadir dirección (POST) ----

    @Test
    @DisplayName("HU-05: sin sesión no se puede añadir una dirección: 401")
    void anadirSinSesionDevuelve401() throws Exception {
        mockMvc.perform(post(URL_DIRECCIONES).contentType(MediaType.APPLICATION_JSON).content(DIRECCION_VALIDA))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("HU-05: un cliente añade la dirección a su propia cuenta: 201")
    void unClienteAnadeUnaDireccionASuCuenta() throws Exception {
        when(direccionService.crearDireccion(eq(ID_CLIENTE), any(DireccionPeticion.class))).thenReturn(
                new DireccionRespuesta("d1", "Calle Toledo", "12", null, "13001", "Ciudad Real", "Ciudad Real"));

        mockMvc.perform(post(URL_DIRECCIONES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(DIRECCION_VALIDA))
                .andExpect(status().isCreated());

        // Se guarda con el id de la sesión del cliente
        verify(direccionService).crearDireccion(eq(ID_CLIENTE), any(DireccionPeticion.class));
    }

    @Test
    @DisplayName("HU-05: un vendedor no puede añadir direcciones: 403")
    void unVendedorNoPuedeAnadirDirecciones() throws Exception {
        mockMvc.perform(post(URL_DIRECCIONES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .contentType(MediaType.APPLICATION_JSON).content(DIRECCION_VALIDA))
                .andExpect(status().isForbidden());

        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("Un administrador no tiene direcciones: 403")
    void unAdministradorRecibe403() throws Exception {
        mockMvc.perform(get(URL_DIRECCIONES).header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(direccionService);
    }

    // ---- HU-08 y HU-09: modificar (PUT) y eliminar (DELETE) ----

    @Test
    @DisplayName("HU-08/09: sin sesión no se puede modificar ni eliminar una dirección: 401")
    void modificarYEliminarSinSesionDevuelven401() throws Exception {
        mockMvc.perform(put(URL_DIRECCIONES + "/d1").contentType(MediaType.APPLICATION_JSON).content(DIRECCION_VALIDA))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete(URL_DIRECCIONES + "/d1"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(direccionService);
    }

    @Test
    @DisplayName("HU-08: un cliente modifica una dirección buscándola en su propia cuenta: 200")
    void unClienteModificaUnaDireccionDeSuCuenta() throws Exception {
        when(direccionService.modificarDireccion(eq(ID_CLIENTE), eq("d1"), any(DireccionPeticion.class))).thenReturn(
                new DireccionRespuesta("d1", "Calle Toledo", "12", null, "13001", "Ciudad Real", "Ciudad Real"));

        mockMvc.perform(put(URL_DIRECCIONES + "/d1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE))
                        .contentType(MediaType.APPLICATION_JSON).content(DIRECCION_VALIDA))
                .andExpect(status().isOk());

        // El cliente sale de la sesión: aunque alguien conozca el id de una dirección ajena, se busca en la suya
        verify(direccionService).modificarDireccion(eq(ID_CLIENTE), eq("d1"), any(DireccionPeticion.class));
    }

    @Test
    @DisplayName("HU-09: un cliente elimina una dirección de su propia cuenta: 204")
    void unClienteEliminaUnaDireccionDeSuCuenta() throws Exception {
        mockMvc.perform(delete(URL_DIRECCIONES + "/d1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_CLIENTE)))
                .andExpect(status().isNoContent());

        verify(direccionService).eliminarDireccion(ID_CLIENTE, "d1");
    }

    @Test
    @DisplayName("HU-08/09: un vendedor o un administrador no pueden modificar ni eliminar direcciones: 403")
    void vendedorYAdministradorNoPuedenModificarNiEliminar() throws Exception {
        mockMvc.perform(put(URL_DIRECCIONES + "/d1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_VENDEDOR))
                        .contentType(MediaType.APPLICATION_JSON).content(DIRECCION_VALIDA))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete(URL_DIRECCIONES + "/d1").header(HttpHeaders.AUTHORIZATION, bearer(TOKEN_ADMIN)))
                .andExpect(status().isForbidden());

        verifyNoInteractions(direccionService);
    }
}
