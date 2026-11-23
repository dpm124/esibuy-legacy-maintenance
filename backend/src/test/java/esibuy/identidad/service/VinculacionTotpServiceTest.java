
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.identidad.repository.UsuarioRepository;
import esibuy.security.mfa.CifradoTotpService;
import esibuy.security.mfa.TotpService;

/**
 * Pruebas unitarias de la confirmación de vinculación TOTP.
 *
 * Verifican las condiciones de activación y la interacción
 * con MongoDB sin utilizar una base de datos real.
 */
@ExtendWith(MockitoExtension.class)
class VinculacionTotpServiceTest {

    private static final String TOKEN = "token-temporal-prueba";
    private static final String USUARIO_ID = "507f1f77bcf86cd799439011";
    private static final String CODIGO = "123456";
    private static final String SECRETO = "SECRETO_BASE32_PRUEBA";

    @Mock
    private AutenticacionPendienteService procesos;

    @Mock
    private UsuarioRepository usuarios;

    @Mock
    private ConfiguracionTotpRepository configuraciones;

    @Mock
    private TotpService totpService;

    @Mock
    private CifradoTotpService cifradoService;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private ConfiguracionTotp configuracion;

    @Mock
    private PasswordEncoder passwordEncoder;

    private VinculacionTotpService servicio;

    @BeforeEach
    void preparar() {
        lenient().when(passwordEncoder.encode(anyString()))
                .thenAnswer(inv -> "hash-" + inv.getArgument(0));

        servicio = new VinculacionTotpService(
                procesos,
                usuarios,
                configuraciones,
                totpService,
                cifradoService,
                mongoTemplate,
                passwordEncoder);
    }

    
        @Test
        void debeActivarConfiguracionConCodigoCorrecto() {
        prepararConfiguracionPendiente();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));

        when(procesos.reservarActivacionTotp(TOKEN, USUARIO_ID))
                .thenReturn(true);

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class)))
                .thenReturn(configuracion);

        when(procesos.finalizarActivacionTotp(TOKEN, USUARIO_ID))
                .thenReturn(true);

        List<String> codigos = servicio.confirmarVinculacion(TOKEN, CODIGO);
        assertNotNull(codigos);
        assertEquals(8, codigos.size());

        InOrder orden = inOrder(procesos, mongoTemplate);

        orden.verify(procesos)
                .reservarActivacionTotp(TOKEN, USUARIO_ID);

        orden.verify(mongoTemplate).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class));

        orden.verify(procesos)
                .finalizarActivacionTotp(TOKEN, USUARIO_ID);
        }


    @Test
    void debeRegistrarIntentoCuandoCodigoEsIncorrecto() {
        prepararConfiguracionPendiente();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.empty());

        List<String> codigos = servicio.confirmarVinculacion(TOKEN, CODIGO);
        assertTrue(codigos.isEmpty());

        verify(procesos).registrarIntentoFallido(
                TOKEN,
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE);

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void debeRechazarProcesoInexistenteOCaducado() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO));

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void debeRechazarEstadoDeAutenticacionIncorrecto() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        assertThrows(IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO));

        verifyNoInteractions(usuarios, mongoTemplate);
    }

    @Test
    void debeRechazarUsuarioBloqueado() {
        prepararProceso(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE);
        prepararUsuario(EstadoUsuario.BLOQUEADO);

        assertThrows(IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO));

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void debeRechazarConfiguracionNoPendiente() {
        prepararProceso(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE);
        prepararUsuario(EstadoUsuario.ACTIVO);

        when(configuraciones.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracion));

        when(configuracion.estaPendiente(any(Instant.class)))
                .thenReturn(false);

        assertThrows(IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO));

        verifyNoInteractions(mongoTemplate);
    }

    
        @Test
        void debeRechazarConfiguracionAsociadaAOtroProceso() {
        prepararProceso(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE);

        prepararUsuario(EstadoUsuario.ACTIVO);

        when(configuraciones.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracion));

        when(configuracion.estaPendiente(any(Instant.class)))
                .thenReturn(true);

        when(configuracion.getHashTokenProcesoConfiguracion())
                .thenReturn("hash-de-otro-proceso");

        assertThrows(
                IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO)
        );

        verifyNoInteractions(
                cifradoService,
                totpService,
                mongoTemplate
        );
        }

        @Test
        void debeRechazarActivacionSiActualizacionAtomicaFalla() {
        prepararConfiguracionPendiente();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));

        when(procesos.reservarActivacionTotp(TOKEN, USUARIO_ID))
                .thenReturn(true);

        // MongoTemplate devuelve null: no se pudo activar.
        assertThrows(IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO));

        verify(procesos, never())
                .finalizarActivacionTotp(anyString(), anyString());
        }

        
        @Test
        void noDebeActivarSiLaReservaEsRechazada() {
                prepararConfiguracionPendiente();

                when(totpService.buscarPeriodoValido(
                        eq(SECRETO), eq(CODIGO), any(Instant.class)))
                        .thenReturn(OptionalLong.of(100L));

                when(procesos.reservarActivacionTotp(TOKEN, USUARIO_ID))
                        .thenReturn(false);

                assertTrue(servicio.confirmarVinculacion(TOKEN, CODIGO).isEmpty());

                verifyNoInteractions(mongoTemplate);

                verify(procesos, never())
                        .finalizarActivacionTotp(anyString(), anyString());
        }

        @Test
        void debeFallarSiNoPuedeFinalizarLaVinculacion() {
        prepararConfiguracionPendiente();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));

        when(procesos.reservarActivacionTotp(TOKEN, USUARIO_ID))
                .thenReturn(true);

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class)))
                .thenReturn(configuracion);

        when(procesos.finalizarActivacionTotp(TOKEN, USUARIO_ID))
                .thenReturn(false);

        assertThrows(IllegalStateException.class,
                () -> servicio.confirmarVinculacion(TOKEN, CODIGO));
        }

        
        @Test
        void debeRecuperarConfiguracionTotpCaducada() {
        prepararProceso(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE);
        prepararUsuario(EstadoUsuario.ACTIVO);

        when(configuraciones.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracion));

        when(configuracion.getFechaExpiracionConfiguracion())
                .thenReturn(Instant.now().minusSeconds(60));

        when(configuracion.getHashTokenProcesoConfiguracion())
                .thenReturn("hash-proceso-anterior");

        when(totpService.generarSecreto())
                .thenReturn("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");

        when(cifradoService.cifrar(
                eq(USUARIO_ID), anyString()))
                .thenReturn(new esibuy.security.mfa.SecretoTotpCifrado(
                        "nuevo-cifrado", "nuevo-vector"));

        Instant ahora = Instant.now();

        ConfiguracionTotp renovada = mock(ConfiguracionTotp.class);

        when(renovada.estaPendiente(any(Instant.class)))
                .thenReturn(true);

        when(renovada.getHashTokenProcesoConfiguracion())
                .thenReturn("hash-prueba");

        when(renovada.getSecretoCifrado())
                .thenReturn("nuevo-cifrado");

        when(renovada.getVectorInicializacion())
                .thenReturn("nuevo-vector");

        when(renovada.getFechaExpiracionConfiguracion())
                .thenReturn(ahora.plusSeconds(600));

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class)))
                .thenReturn(renovada);

        when(cifradoService.descifrar(
                USUARIO_ID, "nuevo-cifrado", "nuevo-vector"))
                .thenReturn("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");

        var resultado = servicio.prepararVinculacion(TOKEN);

        assertTrue(resultado.uriConfiguracion()
                .contains("otpauth://totp/"));

        assertTrue(resultado.uriConfiguracion()
                .contains("secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"));

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class));
        }





    private void prepararConfiguracionPendiente() {
        prepararProceso(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE);
        prepararUsuario(EstadoUsuario.ACTIVO);

        when(configuraciones.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracion));

        when(configuracion.estaPendiente(any(Instant.class)))
                .thenReturn(true);

        when(configuracion.getSecretoCifrado())
                .thenReturn("secreto-cifrado");

        when(configuracion.getVectorInicializacion())
                .thenReturn("vector");

        when(cifradoService.descifrar(
                USUARIO_ID, "secreto-cifrado", "vector"))
                .thenReturn(SECRETO);
        when(configuracion.getHashTokenProcesoConfiguracion())
                .thenReturn("hash-prueba");
    }

    private void prepararProceso(EstadoAutenticacion estado) {
        Instant ahora = Instant.now();

        AutenticacionPendiente proceso =
                new AutenticacionPendiente(
                        USUARIO_ID,
                        "hash-prueba",
                        estado,
                        ahora,
                        ahora.plusSeconds(600));

        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(proceso));
    }

    private void prepararUsuario(EstadoUsuario estado) {
        Usuario usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setEstado(estado);
        usuario.setEmail("usuario@ejemplo.com");

        when(usuarios.findById(USUARIO_ID))
                .thenReturn(Optional.of(usuario));
    }
}

