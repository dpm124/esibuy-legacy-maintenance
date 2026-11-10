
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.RecuperacionContrasena;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.identidad.repository.RecuperacionContrasenaRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.identidad.service.ControlIntentosAutenticacionService.Factor;
import esibuy.security.contrasenas.PoliticaContrasena;
import esibuy.security.correo.CorreoService;

import java.time.Instant;

import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class RecuperacionContrasenaServiceTest {

    private static final String EMAIL = "test@example.com";
    private static final String IP = "127.0.0.1";
    private static final String TOKEN_VALIDO = "A".repeat(43);
    private static final String NUEVA_CONTRASENA = "ClaveSegura9!";
    private static final String USUARIO_ID = "usuario-123";

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private RecuperacionContrasenaRepository recuperaciones;

    @Mock
    private CorreoService correos;

    @Mock
    private ControlIntentosAutenticacionService controlIntentos;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private PasswordEncoder codificador;

    @Mock
    private PoliticaContrasena politica;

    @Mock
    private SesionService sesiones;

    @Mock
    private AutenticacionPendienteRepository autenticaciones;

    @InjectMocks
    private RecuperacionContrasenaService servicio;

    @BeforeEach
    void preparar() {
        ReflectionTestUtils.setField(
                servicio,
                "urlFrontend",
                "http://localhost:4200");
    }

    private void permitirSolicitudes() {
        when(controlIntentos.permitirIntento(
                Factor.RECUPERACION_IP, IP))
                .thenReturn(true);

        when(controlIntentos.permitirIntento(
                Factor.RECUPERACION_CORREO, EMAIL))
                .thenReturn(true);
    }

    @Test
    void debeRechazarCorreoVacio() {
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.solicitarRecuperacion(" ", IP));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(usuarios, correos, recuperaciones);
    }

    @Test
    void noDebeRevelarSiElCorreoNoExiste() {
        permitirSolicitudes();

        when(usuarios.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        assertDoesNotThrow(
                () -> servicio.solicitarRecuperacion(EMAIL, IP));

        verify(recuperaciones, never())
                .save(any());

        verifyNoInteractions(correos);
    }

    @Test
    void debeBloquearSolicitudCuandoSuperaElLimite() {
        when(controlIntentos.permitirIntento(
                Factor.RECUPERACION_IP, IP))
                .thenReturn(false);

        when(controlIntentos.permitirIntento(
                Factor.RECUPERACION_CORREO, EMAIL))
                .thenReturn(true);

        assertDoesNotThrow(
                () -> servicio.solicitarRecuperacion(EMAIL, IP));

        verify(controlIntentos).permitirIntento(
                Factor.RECUPERACION_IP, IP);

        verify(controlIntentos).permitirIntento(
                Factor.RECUPERACION_CORREO, EMAIL);

        verifyNoInteractions(
                usuarios, recuperaciones, correos);
    }

    @Test
    void debeGenerarTokenYEnviarEnlace() {
        permitirSolicitudes();

        Usuario usuario = new Usuario();
        usuario.setId("usuario-123");
        usuario.setEmail(EMAIL);

        when(usuarios.findByEmail(EMAIL))
                .thenReturn(Optional.of(usuario));

        servicio.solicitarRecuperacion(EMAIL, IP);

        ArgumentCaptor<RecuperacionContrasena> captor =
                ArgumentCaptor.forClass(
                        RecuperacionContrasena.class);

        verify(recuperaciones).save(captor.capture());

        RecuperacionContrasena recuperacion =
                captor.getValue();

        assertEquals(
                "usuario-123",
                recuperacion.getUsuarioId());

        assertFalse(recuperacion.isConsumido());

        assertEquals(
                Duration.ofMinutes(10),
                Duration.between(
                        recuperacion.getFechaCreacion(),
                        recuperacion.getFechaExpiracion()));

        assertTrue(
                recuperacion.getHashToken()
                        .matches("[0-9a-f]{64}"));

        ArgumentCaptor<String> enlaceCaptor =
                ArgumentCaptor.forClass(String.class);

        verify(correos).enviarEnlaceRecuperacion(
                eq(EMAIL),
                enlaceCaptor.capture());

        String enlace = enlaceCaptor.getValue();

        assertTrue(enlace.startsWith(
                "http://localhost:4200/"
                + "restablecer-contrasena?token="));

        String token = enlace.substring(
                enlace.indexOf("token=") + 6);

        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
        assertNotEquals(token, recuperacion.getHashToken());
    }

    
    @Test
    void debeRechazarTokenConFormatoInvalido() {

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.restablecerContrasena(
                        "token-invalido",
                        NUEVA_CONTRASENA));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verifyNoInteractions(
                mongoTemplate,
                usuarios,
                sesiones,
                recuperaciones,
                correos);
    }

    @Test
    void debeRechazarTokenCaducadoOConsumido() {

        // MongoDB no devuelve ninguna recuperación
        // que cumpla las condiciones de validez.
        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.restablecerContrasena(
                        TOKEN_VALIDO,
                        NUEVA_CONTRASENA));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                any(Update.class),
                eq(RecuperacionContrasena.class));

        verifyNoInteractions(
                usuarios,
                sesiones,
                recuperaciones,
                correos);
    }

    @Test
    void debeRechazarContrasenaQueIncumplePolitica() {

        RecuperacionContrasena recuperacion =
                new RecuperacionContrasena(
                        USUARIO_ID,
                        "hash-token",
                        Instant.now(),
                        Instant.now().plusSeconds(600));

        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setEmail(EMAIL);
        usuario.setNombre("Ana");

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                eq(RecuperacionContrasena.class)))
                .thenReturn(recuperacion);

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        doThrow(new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Contraseña no válida"))
                .when(politica)
                .validar("debil", EMAIL, "Ana");

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> servicio.restablecerContrasena(
                        TOKEN_VALIDO, "debil"));

        assertEquals(
                HttpStatus.BAD_REQUEST,
                error.getStatusCode());

        verify(usuarios, never()).save(any(Usuario.class));

        verifyNoInteractions(
                sesiones,
                autenticaciones,
                correos);
    }

    @Test
    void debeRestablecerContrasenaYNotificarTrasCommit() {

        RecuperacionContrasena recuperacion =
                new RecuperacionContrasena(
                        USUARIO_ID,
                        "hash-token",
                        Instant.now(),
                        Instant.now().plusSeconds(600));

        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setEmail(EMAIL);
        usuario.setNombre("Ana");
        usuario.setPasswordHash("hash-anterior");

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                eq(RecuperacionContrasena.class)))
                .thenReturn(recuperacion);

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));

        when(codificador.encode(NUEVA_CONTRASENA))
                .thenReturn("hash-nuevo");

        // Simulamos la sincronización de una transacción.
        TransactionSynchronizationManager.initSynchronization();
        TransactionSynchronizationManager
                .setActualTransactionActive(true);

        try {
            servicio.restablecerContrasena(
                    TOKEN_VALIDO,
                    NUEVA_CONTRASENA);

            verify(politica).validar(
                    NUEVA_CONTRASENA,
                    EMAIL,
                    "Ana");

            assertEquals(
                    "hash-nuevo",
                    usuario.getPasswordHash());

            verify(usuarios).save(usuario);

            verify(sesiones)
                    .revocarSesionesUsuario(USUARIO_ID);

            verify(autenticaciones)
                    .deleteByUsuarioId(USUARIO_ID);

            verify(recuperaciones)
                    .deleteByUsuarioId(USUARIO_ID);

            // Todavía no se ha confirmado la transacción.
            verify(correos, never())
                    .enviarConfirmacionCambioContrasena(EMAIL);

            // Simulamos la notificación de commit.
            for (TransactionSynchronization sincronizacion
                    : TransactionSynchronizationManager
                            .getSynchronizations()) {
                sincronizacion.afterCommit();
            }

            verify(correos)
                    .enviarConfirmacionCambioContrasena(EMAIL);

        } finally {
            TransactionSynchronizationManager
                    .clearSynchronization();

            TransactionSynchronizationManager
                    .setActualTransactionActive(false);
        }
    }

}
