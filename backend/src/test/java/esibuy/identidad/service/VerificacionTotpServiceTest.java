
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

import org.springframework.security.crypto.password.PasswordEncoder;

import org.bson.Document;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import com.mongodb.client.result.UpdateResult;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.security.mfa.CifradoTotpService;
import esibuy.security.mfa.TotpService;

@ExtendWith(MockitoExtension.class)
class VerificacionTotpServiceTest {

    private static final String TOKEN = "token-prueba";
    private static final String USUARIO_ID = "usuario-prueba";
    private static final String HASH = "a".repeat(64);
    private static final String CODIGO = "123456";
    private static final String SECRETO = "secreto-prueba";

    @Mock
    private AutenticacionPendienteService procesos;

    @Mock
    private ConfiguracionTotpRepository configuraciones;

    @Mock
    private TotpService totpService;

    @Mock
    private CifradoTotpService cifradoTotpService;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private AutenticacionPendiente proceso;

    @Mock
    private ConfiguracionTotp configuracion;

    private VerificacionTotpService servicio;

    @Mock
    private ControlIntentosAutenticacionService controlIntentos;

    @Mock
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void preparar() {

        lenient().when(controlIntentos.permitirIntento(
                eq(ControlIntentosAutenticacionService.Factor.TOTP),
                nullable(String.class)
        )).thenReturn(true);

        servicio = new VerificacionTotpService(
                procesos,
                configuraciones,
                totpService,
                cifradoTotpService,
                mongoTemplate,
                controlIntentos,
                passwordEncoder
        );
    }



    @Test
    void debeVerificarTotpYAvanzarProceso() {
        prepararConfiguracion();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class)))
                .thenReturn(configuracion);

        when(proceso.getHashTokenProceso()).thenReturn(HASH);

        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        assertTrue(servicio.verificarSegundoFactor(
                TOKEN, CODIGO));

        ArgumentCaptor<Update> captor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                captor.capture(),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class));

        Document valores = captor.getValue()
                .getUpdateObject()
                .get("$set", Document.class);

        assertEquals(100L, valores.get("ultimoPeriodoAceptado"));

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class));

        verify(procesos, never()).registrarIntentoFallido(
                TOKEN, EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);
    }

    @Test
    void debeRechazarCodigoIncorrecto() {
        prepararConfiguracion();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.empty());

        assertFalse(servicio.verificarSegundoFactor(
                TOKEN, CODIGO));

        verify(procesos).registrarIntentoFallido(
                TOKEN, EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void debeRechazarPeriodoYaUtilizado() {
        prepararConfiguracion();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));

        // MongoDB no encuentra una configuración
        // cuyo último periodo aceptado sea inferior.
        assertFalse(servicio.verificarSegundoFactor(
                TOKEN, CODIGO));

        verify(procesos).registrarIntentoFallido(
                TOKEN, EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        verify(mongoTemplate, never()).updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class));
    }

    @Test
    void debeRechazarCodigoConFormatoInvalido() {
        prepararProceso();

        assertFalse(servicio.verificarSegundoFactor(
                TOKEN, "ABC123"));

        verify(procesos).registrarIntentoFallido(
                TOKEN, EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        verifyNoInteractions(
                configuraciones, totpService,
                cifradoTotpService, mongoTemplate);
    }

    @Test
    void debeRechazarProcesoEnEstadoIncorrecto() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(proceso));

        when(proceso.getEstado())
                .thenReturn(EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);

        assertFalse(servicio.verificarSegundoFactor(
                TOKEN, CODIGO));

        verifyNoInteractions(
                configuraciones, totpService,
                cifradoTotpService, mongoTemplate);
    }

    @Test
    void debeFallarSiNoPuedeFinalizarElProceso() {
        prepararConfiguracion();

        when(totpService.buscarPeriodoValido(
                eq(SECRETO), eq(CODIGO), any(Instant.class)))
                .thenReturn(OptionalLong.of(100L));

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class)))
                .thenReturn(configuracion);

        when(proceso.getHashTokenProceso()).thenReturn(HASH);

        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));

        assertThrows(
                IllegalStateException.class,
                () -> servicio.verificarSegundoFactor(
                        TOKEN, CODIGO));
    }

    @Test
    void debeVerificarCodigoRespaldoYAvanzarProceso() {
        prepararProceso();
        when(proceso.getUsuarioId()).thenReturn(USUARIO_ID);
        when(configuraciones.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(configuracion));
        when(configuracion.estaActiva()).thenReturn(true);
        when(configuracion.getCodigosRespaldo()).thenReturn(List.of("hash-87654321"));
        when(passwordEncoder.matches("87654321", "hash-87654321")).thenReturn(true);

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class)))
                .thenReturn(configuracion);

        when(proceso.getHashTokenProceso()).thenReturn(HASH);

        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        assertTrue(servicio.verificarSegundoFactor(TOKEN, "87654321"));

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(ConfiguracionTotp.class));

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class));
    }

    @Test
    void debeRechazarCodigoRespaldoIncorrecto() {
        prepararProceso();
        when(proceso.getUsuarioId()).thenReturn(USUARIO_ID);
        when(configuraciones.findByUsuarioId(USUARIO_ID)).thenReturn(Optional.of(configuracion));
        when(configuracion.estaActiva()).thenReturn(true);
        when(configuracion.getCodigosRespaldo()).thenReturn(List.of("hash-otro"));
        when(passwordEncoder.matches("87654321", "hash-otro")).thenReturn(false);

        assertFalse(servicio.verificarSegundoFactor(TOKEN, "87654321"));
        verify(procesos).registrarIntentoFallido(TOKEN, EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);
    }

    @Test
    void debeRechazarCodigoConLongitudInvalida() {
        prepararProceso();
        when(proceso.getUsuarioId()).thenReturn(USUARIO_ID);

        assertFalse(servicio.verificarSegundoFactor(TOKEN, "12345"));
        assertFalse(servicio.verificarSegundoFactor(TOKEN, "1234567"));
        assertFalse(servicio.verificarSegundoFactor(TOKEN, "123456789"));
        assertFalse(servicio.verificarSegundoFactor(TOKEN, "abcdef"));
    }

    private void prepararProceso() {
        when(procesos.buscarProcesoVigente(TOKEN))
                .thenReturn(Optional.of(proceso));

        when(proceso.getEstado())
                .thenReturn(EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);
    }

    private void prepararConfiguracion() {
        prepararProceso();

        when(proceso.getUsuarioId()).thenReturn(USUARIO_ID);

        when(configuraciones.findByUsuarioId(USUARIO_ID))
                .thenReturn(Optional.of(configuracion));

        when(configuracion.estaActiva()).thenReturn(true);

        when(configuracion.getSecretoCifrado())
                .thenReturn("cifrado-prueba");

        when(configuracion.getVectorInicializacion())
                .thenReturn("vector-prueba");

        when(cifradoTotpService.descifrar(
                USUARIO_ID, "cifrado-prueba", "vector-prueba"))
                .thenReturn(SECRETO);
    }
}
