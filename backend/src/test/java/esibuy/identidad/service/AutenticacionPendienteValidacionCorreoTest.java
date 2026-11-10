
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;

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

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.security.correo.CodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Pruebas unitarias del consumo de códigos OTP.
 */
@ExtendWith(MockitoExtension.class)
class AutenticacionPendienteValidacionCorreoTest {

    private static final String TOKEN = "token-prueba";
    private static final String USUARIO_ID = "usuario-prueba";
    private static final String HASH = "a".repeat(64);
    private static final String CODIGO = "123456";

    @Mock
    private AutenticacionPendienteRepository repositorio;

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private CodigoCorreoService codigoCorreoService;

    private AutenticacionPendienteService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AutenticacionPendienteService(
                mongoTemplate,
                codigoCorreoService,
                repositorio);
    }

    @Test
    void debeConsumirCodigoCorrectoDelTercerFactor() {
        prepararProceso(EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);
        prepararVerificador(FinalidadCodigoCorreo.TERCER_FACTOR);

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(crearProceso(
                        EstadoAutenticacion.TERCER_FACTOR_VERIFICADO));

        assertTrue(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO));

        ArgumentCaptor<Update> captor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                captor.capture(),
                any(FindAndModifyOptions.class),
                eq(AutenticacionPendiente.class));

        Document cambios = captor.getValue().getUpdateObject();
        Document valores = cambios.get("$set", Document.class);

        assertEquals(true, valores.get("codigoCorreoConsumido"));
        assertEquals(
                EstadoAutenticacion.TERCER_FACTOR_VERIFICADO,
                valores.get("estado"));

        assertTrue(cambios.containsKey("$unset"));

        verify(mongoTemplate, never()).updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class));
    }

    @Test
    void debePermitirConfigurarTotpTrasConfirmarCorreo() {
        prepararProceso(
                EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE);

        prepararVerificador(FinalidadCodigoCorreo.VINCULACION_TOTP);

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(crearProceso(
                        EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE));

        assertTrue(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.VINCULACION_TOTP,
                CODIGO));

        ArgumentCaptor<Update> captor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).findAndModify(
                any(Query.class),
                captor.capture(),
                any(FindAndModifyOptions.class),
                eq(AutenticacionPendiente.class));

        Document valores = captor.getValue()
                .getUpdateObject()
                .get("$set", Document.class);

        assertEquals(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                valores.get("estado"));

        assertNotNull(valores.get("fechaExpiracion"));
    }

    @Test
    void debeRegistrarIntentoConCodigoIncorrecto() {
        prepararProceso(EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);
        prepararVerificador(FinalidadCodigoCorreo.TERCER_FACTOR);

        // Por defecto, findAndModify devuelve null:
        // ningún documento coincide con el código incorrecto.
        assertFalse(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO));

        ArgumentCaptor<Update> captor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                captor.capture(),
                eq(AutenticacionPendiente.class));

        Document incrementos = captor.getValue()
                .getUpdateObject()
                .get("$inc", Document.class);

        assertEquals(1, incrementos.get("intentosFallidos"));
    }

    @Test
    void debeContabilizarCodigoConFormatoInvalido() {
        prepararProceso(EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);

        assertFalse(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                "ABCDEF"));

        verifyNoInteractions(codigoCorreoService);

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class));
    }

    @Test
    void debeRechazarEstadoIncompatible() {
        prepararProceso(EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        assertFalse(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO));

        verifyNoInteractions(codigoCorreoService, mongoTemplate);
    }

    @Test
    void debeRechazarProcesoInexistente() {
        assertFalse(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO));

        verifyNoInteractions(codigoCorreoService, mongoTemplate);
    }

    @Test
    void debeRechazarCodigoYaVerificado() {
        prepararProceso(
                EstadoAutenticacion.TERCER_FACTOR_VERIFICADO);

        assertFalse(servicio.validarYConsumirCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO));

        verifyNoInteractions(codigoCorreoService, mongoTemplate);
    }

    private void prepararProceso(EstadoAutenticacion estado) {
        when(repositorio.findByHashTokenProceso(anyString()))
                .thenReturn(Optional.of(crearProceso(estado)));
    }

    private void prepararVerificador(FinalidadCodigoCorreo finalidad) {
        when(codigoCorreoService.generarVerificador(
                HASH, finalidad, CODIGO))
                .thenReturn("verificador-prueba");
    }

    private AutenticacionPendiente crearProceso(
            EstadoAutenticacion estado) {

        Instant ahora = Instant.now();

        return new AutenticacionPendiente(
                USUARIO_ID,
                HASH,
                estado,
                ahora,
                ahora.plusSeconds(600));
    }
}
