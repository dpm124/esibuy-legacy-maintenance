package esibuy.TDD;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Sesion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.SesionRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.SesionService;
import esibuy.tienda.service.ProductoService;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import static org.mockito.ArgumentMatchers.eq;

/**
 * Inventario de pruebas previstas para HU-07 (cierre de sesión) y tests RED ejecutables.
 */

    // Servicio
    // buscarSesionVigente_sesionActiva_laDevuelve: una sesión activa y sin caducar sirve para entrar.
    // buscarSesionVigente_sesionCerrada_noLaDevuelve: una sesión cerrada ya no sirve, aunque no haya caducado.
    // buscarSesionVigente_sesionCaducada_noLaDevuelve: una sesión caducada no sirve, aunque nadie la haya cerrado.
    // buscarSesionVigente_tokenInventado_noDevuelveNada: un token que no existe no sirve.
    // buscarSesionVigente_buscaPorElHashDelToken: busca por el hash del token, nunca por el token en claro.
    // cerrarSesion_sesionActiva_laCierraYLaGuarda: marca la sesión como cerrada y la guarda.
    // cerrarSesion_dosVeces_noFallaNiVuelveAGuardar: cerrar sesión nunca falla y no repite el guardado.
    // cerrarSesion_tokenInventado_noFallaNiGuarda: no da pistas a quien pruebe tokens al azar.
    // cerrarSesion_soloCierraLaSesionDeEseToken: las sesiones del mismo usuario en otros dispositivos siguen abiertas.
    // sesion_dejaDeEstarVigenteJustoAlCaducar: la sesión vale hasta el instante exacto de su caducidad.

    // Endpoint y validación HTTP
    // cerrarSesion_conToken_devuelve204YCierraEseToken: cierra la sesión del token enviado y responde sin contenido.
    // cerrarSesion_sinToken_devuelve204SinCerrarNada: cerrar sesión nunca falla para el usuario.
    // cerrarSesion_cabeceraSinToken_devuelve204SinCerrarNada: una cabecera "Bearer" vacía no cierra nada.
    // consultarSesionActual_sesionVigente_devuelve200ConLaSesion: la API reconoce un token vigente.
    // consultarSesionActual_sesionCerrada_devuelve401: tras cerrar sesión pide iniciarla de nuevo.
    // consultarSesionActual_sinToken_devuelve401: sin token también pide iniciar sesión.

    // Autorización
    // conSesionVigente_puedeEntrarEnSuZonaPrivada: con la sesión abierta el usuario entra en su parte de la aplicación.
    // trasCerrarSesion_noPuedeEntrarEnSuZonaPrivada: el token de una sesión cerrada ya no da acceso.
    // sinSesion_noPuedeEntrarEnSuZonaPrivada: sin sesión no hay acceso.

    // Persistencia
    // iniciarSesion_guardaElHashDelTokenEnMongo: en MongoDB se guarda el hash del token, nunca el token.
    // cerrarSesion_quedaCerradaEnMongo: la sesión queda cerrada en MongoDB, también si se cierra dos veces.
    // cerrarSesion_noCierraLasSesionesDeOtrosDispositivos: cerrar en un dispositivo no cierra los demás.
    // trasCerrarSesion_hayQueVolverAIniciarSesion: recorrido completo por la API con MongoDB real.

@SpringBootTest
@AutoConfigureMockMvc
class HU07CodigoTDDTest {

    private static final String URL_CERRAR_SESION = "/api/sesiones/cerrar";
    private static final String URL_SESION_ACTUAL = "/api/sesiones/actual";
    private static final String URL_ZONA_PRIVADA_VENDEDOR = "/api/productos/mis-productos";
    private static final String MENSAJE_SESION_TERMINADA = "La sesión ha terminado. Inicia sesión de nuevo.";
    private static final String TOKEN_CLIENTE = "token-cliente-hu07";
    private static final String TOKEN_VENDEDOR = "token-vendedor-hu07";
    private static final String TOKEN_SESION_CERRADA = "token-sesion-cerrada-hu07";
    private static final String ID_CLIENTE = "cliente-hu07";
    private static final String ID_VENDEDOR = "vendedor-hu07";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SesionService sesionService;

    @MockitoBean
    private UsuarioRepository usuarioRepository;

    @MockitoBean
    private ProductoService productoService;

    @BeforeEach
    void prepararSesiones() {
        // Cualquier token que no se prepare aquí, como el de una sesión ya cerrada, no tiene sesión vigente
        when(sesionService.buscarSesionVigente(any())).thenReturn(Optional.empty());
        sesionVigente(TOKEN_CLIENTE, ID_CLIENTE, RolUsuario.CLIENTE);
        sesionVigente(TOKEN_VENDEDOR, ID_VENDEDOR, RolUsuario.VENDEDOR);
    }

    /** Hace que el token tenga una sesión vigente de un usuario ACTIVO con ese rol. */
    private void sesionVigente(String token, String usuarioId, RolUsuario rol) {
        Sesion sesion = new Sesion(usuarioId, "hash", Instant.now(), Instant.now().plusSeconds(3600));
        when(sesionService.buscarSesionVigente(token)).thenReturn(Optional.of(sesion));
        when(usuarioRepository.findById(usuarioId)).thenReturn(Optional.of(
                new Usuario(usuarioId, "Nombre", "Apellidos", usuarioId + "@esibuy.com",
                        rol, EstadoUsuario.ACTIVO, Instant.now())));
    }

    /** Cabecera Authorization con el token, como la envía el frontend. */
    private static String bearer(String token) {
        return "Bearer " + token;
    }

    /** Lanza la petición con el token de una sesión. */
    private ResultActions peticionConSesion(MockHttpServletRequestBuilder peticion, String token) throws Exception {
        return mockMvc.perform(peticion.header(HttpHeaders.AUTHORIZATION, bearer(token)));
    }

    /** Lanza la petición sin cabecera Authorization. */
    private ResultActions peticionSinSesion(MockHttpServletRequestBuilder peticion) throws Exception {
        return mockMvc.perform(peticion);
    }

    @Test
    @DisplayName("Cerrar sesión responde 204 y cierra la sesión de ese token")
    void cerrarSesion_conToken_devuelve204YCierraEseToken() throws Exception {
        peticionConSesion(post(URL_CERRAR_SESION), TOKEN_CLIENTE)
                .andExpect(status().isNoContent());

        verify(sesionService).cerrarSesion(TOKEN_CLIENTE);
    }

    @Test
    @DisplayName("Cerrar sesión sin token también responde 204 y no cierra nada")
    void cerrarSesion_sinToken_devuelve204SinCerrarNada() throws Exception {
        peticionSinSesion(post(URL_CERRAR_SESION))
                .andExpect(status().isNoContent());

        verify(sesionService, never()).cerrarSesion(any());
    }

    @Test
    @DisplayName("Cerrar sesión con la cabecera Bearer vacía responde 204 y no cierra nada")
    void cerrarSesion_cabeceraSinToken_devuelve204SinCerrarNada() throws Exception {
        mockMvc.perform(post(URL_CERRAR_SESION).header(HttpHeaders.AUTHORIZATION, "Bearer   "))
                .andExpect(status().isNoContent());

        verify(sesionService, never()).cerrarSesion(any());
    }

    @Test
    @DisplayName("Con una sesión vigente, la API la reconoce")
    void consultarSesionActual_sesionVigente_devuelve200ConLaSesion() throws Exception {
        peticionConSesion(get(URL_SESION_ACTUAL), TOKEN_CLIENTE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(ID_CLIENTE))
                .andExpect(jsonPath("$.fechaExpiracion").exists());
    }

    @Test
    @DisplayName("Con una sesión cerrada, la API pide iniciar sesión de nuevo")
    void consultarSesionActual_sesionCerrada_devuelve401() throws Exception {
        peticionConSesion(get(URL_SESION_ACTUAL), TOKEN_SESION_CERRADA)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value(MENSAJE_SESION_TERMINADA));
    }

    @Test
    @DisplayName("Sin token, la API pide iniciar sesión")
    void consultarSesionActual_sinToken_devuelve401() throws Exception {
        peticionSinSesion(get(URL_SESION_ACTUAL))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value(MENSAJE_SESION_TERMINADA));
    }

    @Test
    @DisplayName("Con la sesión abierta, el usuario entra en su parte de la aplicación")
    void conSesionVigente_puedeEntrarEnSuZonaPrivada() throws Exception {
        peticionConSesion(get(URL_ZONA_PRIVADA_VENDEDOR), TOKEN_VENDEDOR)
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Tras cerrar sesión, el mismo token ya no da acceso")
    void trasCerrarSesion_noPuedeEntrarEnSuZonaPrivada() throws Exception {
        peticionConSesion(get(URL_ZONA_PRIVADA_VENDEDOR), TOKEN_SESION_CERRADA)
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(productoService);
    }

    @Test
    @DisplayName("Sin sesión no se puede entrar")
    void sinSesion_noPuedeEntrarEnSuZonaPrivada() throws Exception {
        peticionSinSesion(get(URL_ZONA_PRIVADA_VENDEDOR))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(productoService);
    }
}

@ExtendWith(MockitoExtension.class)
class HU07ServicioTDDTest {

    private static final String USUARIO_ID = new ObjectId().toHexString();
    private static final String TOKEN = "token-hu07";

    @Mock
    private SesionRepository sesionRepository;

    @InjectMocks
    private SesionService sesionService;

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private MongoTemplate mongoTemplate;

    private void prepararSesionRenovable(Sesion sesion) {
        Usuario usuario = new Usuario(
                USUARIO_ID,
                "Usuario",
                "Prueba",
                "usuario@ejemplo.test",
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO,
                Instant.now());

        when(usuarioRepository.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(Sesion.class)))
                .thenReturn(sesion);
    }


    @Test
    @DisplayName("Una sesión activa y sin caducar sirve para entrar")
    void buscarSesionVigente_sesionActiva_laDevuelve() {
        Sesion sesion = sesion(TOKEN, Instant.now().plus(Duration.ofHours(2)));
        when(sesionRepository.findByToken(hash(TOKEN))).thenReturn(Optional.of(sesion));
        prepararSesionRenovable(sesion);
        assertThat(sesionService.buscarSesionVigente(TOKEN)).contains(sesion);
    }

    @Test
    @DisplayName("Una sesión cerrada ya no sirve, aunque no haya caducado")
    void buscarSesionVigente_sesionCerrada_noLaDevuelve() {
        Sesion sesion = sesion(TOKEN, Instant.now().plus(Duration.ofHours(2)));
        sesion.cerrar();
        when(sesionRepository.findByToken(hash(TOKEN))).thenReturn(Optional.of(sesion));

        assertThat(sesionService.buscarSesionVigente(TOKEN)).isEmpty();
    }

    @Test
    @DisplayName("Una sesión caducada no sirve, aunque nadie la haya cerrado")
    void buscarSesionVigente_sesionCaducada_noLaDevuelve() {
        Sesion sesion = sesion(TOKEN, Instant.now().minus(Duration.ofMinutes(1)));
        when(sesionRepository.findByToken(hash(TOKEN))).thenReturn(Optional.of(sesion));

        assertThat(sesionService.buscarSesionVigente(TOKEN)).isEmpty();
    }

    @Test
    @DisplayName("Un token inventado no sirve")
    void buscarSesionVigente_tokenInventado_noDevuelveNada() {
        assertThat(sesionService.buscarSesionVigente("token-inventado")).isEmpty();
    }

    @Test
    @DisplayName("La sesión se busca por el hash del token, nunca por el token en claro")
    void buscarSesionVigente_buscaPorElHashDelToken() {
        sesionService.buscarSesionVigente(TOKEN);

        verify(sesionRepository).findByToken(hash(TOKEN));
        verify(sesionRepository, never()).findByToken(TOKEN);
    }

    @Test
    @DisplayName("Cerrar sesión marca la sesión como cerrada y la guarda")
    void cerrarSesion_sesionActiva_laCierraYLaGuarda() {
        Sesion sesion = sesion(TOKEN, Instant.now().plus(Duration.ofHours(2)));
        when(sesionRepository.findByToken(hash(TOKEN))).thenReturn(Optional.of(sesion));

        sesionService.cerrarSesion(TOKEN);

        ArgumentCaptor<Sesion> captor = ArgumentCaptor.forClass(Sesion.class);
        verify(sesionRepository).save(captor.capture());
        assertThat(captor.getValue().isActiva()).isFalse();
    }

    @Test
    @DisplayName("Cerrar sesión dos veces no da error ni vuelve a guardar")
    void cerrarSesion_dosVeces_noFallaNiVuelveAGuardar() {
        Sesion sesion = sesion(TOKEN, Instant.now().plus(Duration.ofHours(2)));
        when(sesionRepository.findByToken(hash(TOKEN))).thenReturn(Optional.of(sesion));
        sesionService.cerrarSesion(TOKEN);

        assertThatCode(() -> sesionService.cerrarSesion(TOKEN)).doesNotThrowAnyException();

        verify(sesionRepository, times(1)).save(sesion);
    }

    @Test
    @DisplayName("Cerrar sesión con un token inventado no da error ni guarda nada")
    void cerrarSesion_tokenInventado_noFallaNiGuarda() {
        assertThatCode(() -> sesionService.cerrarSesion("token-inventado")).doesNotThrowAnyException();

        verify(sesionRepository, never()).save(any(Sesion.class));
    }

    @Test
    @DisplayName("Cerrar sesión solo cierra esa sesión, no las del mismo usuario en otros dispositivos")
    void cerrarSesion_soloCierraLaSesionDeEseToken() {
        Sesion sesionOrdenador = sesion("token-ordenador", Instant.now().plus(Duration.ofHours(2)));
        Sesion sesionMovil = sesion("token-movil", Instant.now().plus(Duration.ofHours(2)));
        when(sesionRepository.findByToken(hash("token-ordenador"))).thenReturn(Optional.of(sesionOrdenador));
        when(sesionRepository.findByToken(hash("token-movil"))).thenReturn(Optional.of(sesionMovil));

        prepararSesionRenovable(sesionMovil);
        sesionService.cerrarSesion("token-ordenador");

        assertThat(sesionService.buscarSesionVigente("token-ordenador")).isEmpty();
        assertThat(sesionService.buscarSesionVigente("token-movil")).contains(sesionMovil);
        verify(sesionRepository, never()).save(sesionMovil);
    }

    @Test
    @DisplayName("Una sesión deja de servir justo en el instante en que caduca")
    void sesion_dejaDeEstarVigenteJustoAlCaducar() {
        Instant caducidad = Instant.parse("2026-10-07T12:00:00Z");
        Sesion sesion = sesion(TOKEN, caducidad);

        assertThat(sesion.estaVigente(caducidad.minusMillis(1))).isTrue();
        assertThat(sesion.estaVigente(caducidad)).isFalse();
    }

    /** Sesión activa del token que caduca en el instante indicado (dura lo mismo que una sesión real). */
    private static Sesion sesion(String token, Instant expiracion) {
        return new Sesion(USUARIO_ID, hash(token), expiracion.minus(SesionService.DURACION_SESION), expiracion);
    }

    /** Hash SHA-256 en hexadecimal: es lo que la colección "sesiones" guarda en lugar del token. */
    private static String hash(String token) {
        try {
            byte[] resumen = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumen);
        } catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException(excepcion);
        }
    }

}

@SpringBootTest(properties = "spring.mongodb.uri=mongodb://localhost:27017/esibuy_test")
@AutoConfigureMockMvc
class HU07PersistenciaTDDTest {

    private static final String COLECCION_SESIONES = "sesiones";
    private static final String URL_CERRAR_SESION = "/api/sesiones/cerrar";
    private static final String URL_SESION_ACTUAL = "/api/sesiones/actual";
    private static final String USUARIO_ID = new ObjectId().toHexString();

    @Autowired
    private SesionService sesionService;

    @Autowired
    private SesionRepository sesionRepository;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @BeforeEach
    void prepararColecciones() {
        mongoTemplate.dropCollection(COLECCION_SESIONES);

        Usuario usuario = new Usuario(
                USUARIO_ID,
                "Usuario",
                "Prueba",
                "sesion-hu07-" + USUARIO_ID + "@ejemplo.test",
                RolUsuario.CLIENTE,
                EstadoUsuario.ACTIVO,
                Instant.now());

        usuarioRepository.save(usuario);
    }

    @AfterEach
    void limpiarColecciones() {
        mongoTemplate.dropCollection(COLECCION_SESIONES);
        usuarioRepository.deleteById(USUARIO_ID);
    }

    @Test
    @DisplayName("Al iniciar sesión se guarda en MongoDB el hash del token, no el token")
    void iniciarSesion_guardaElHashDelTokenEnMongo() {
        String token = sesionService.iniciarSesion(USUARIO_ID).token();

        List<Sesion> sesiones = sesionRepository.findAll();
        assertThat(sesiones).hasSize(1);
        assertThat(sesiones.get(0).getToken()).isNotEqualTo(token).matches("[0-9a-f]{64}");
        assertThat(sesiones.get(0).isActiva()).isTrue();
    }

    @Test
    @DisplayName("Al cerrar sesión, la sesión queda cerrada en MongoDB (también si se cierra dos veces)")
    void cerrarSesion_quedaCerradaEnMongo() {
        String token = sesionService.iniciarSesion(USUARIO_ID).token();

        sesionService.cerrarSesion(token);
        sesionService.cerrarSesion(token);

        List<Sesion> sesiones = sesionRepository.findAll();
        assertThat(sesiones).hasSize(1);
        assertThat(sesiones.get(0).isActiva()).isFalse();
    }

    @Test
    @DisplayName("Cerrar sesión en un dispositivo no cierra la sesión de los demás")
    void cerrarSesion_noCierraLasSesionesDeOtrosDispositivos() {
        String tokenOrdenador = sesionService.iniciarSesion(USUARIO_ID).token();
        String tokenMovil = sesionService.iniciarSesion(USUARIO_ID).token();

        sesionService.cerrarSesion(tokenOrdenador);

        assertThat(sesionService.buscarSesionVigente(tokenOrdenador)).isEmpty();
        assertThat(sesionService.buscarSesionVigente(tokenMovil)).isPresent();
    }

    @Test
    @DisplayName("Recorrido completo por la API: tras cerrar sesión hay que volver a iniciarla")
    void trasCerrarSesion_hayQueVolverAIniciarSesion() throws Exception {
        String token = sesionService.iniciarSesion(USUARIO_ID).token();

        mockMvc.perform(get(URL_SESION_ACTUAL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuarioId").value(USUARIO_ID));
        mockMvc.perform(post(URL_CERRAR_SESION).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());
        mockMvc.perform(get(URL_SESION_ACTUAL).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized());

        assertThat(sesionService.buscarSesionVigente(token)).isEmpty();
    }

}
