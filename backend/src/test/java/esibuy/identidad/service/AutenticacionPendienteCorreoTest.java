
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
 * Pruebas de emisión y persistencia de códigos OTP de correo.
 */
@ExtendWith(MockitoExtension.class)
class AutenticacionPendienteCorreoTest {

    private static final String TOKEN = "token-prueba";
    private static final String USUARIO_ID = "usuario-prueba";
    private static final String HASH_PROCESO = "a".repeat(64);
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
    void debePrepararCodigoParaTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.TERCER_FACTOR_PENDIENTE);

        when(codigoCorreoService.generarCodigo())
                .thenReturn(CODIGO);

        when(codigoCorreoService.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO))
                .thenReturn("verificador-hmac");

        when(mongoTemplate.findAndModify(
                any(Query.class),
                any(Update.class),
                any(FindAndModifyOptions.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(crearProceso(
                        EstadoAutenticacion.TERCER_FACTOR_PENDIENTE));

        Optional<String> resultado = servicio.prepararCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR);

        assertEquals(Optional.of(CODIGO), resultado);
    }

    @Test
    void debeRechazarFinalidadIncompatibleConEstado() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        Optional<String> resultado = servicio.prepararCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR);

        assertTrue(resultado.isEmpty());

        verifyNoInteractions(
                codigoCorreoService,
                mongoTemplate);
    }

    @Test
    void debeRechazarEmisionCuandoMongoNoActualiza() {
        prepararProceso(
                EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE);

        when(codigoCorreoService.generarCodigo())
                .thenReturn(CODIGO);

        when(codigoCorreoService.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.VINCULACION_TOTP,
                CODIGO))
                .thenReturn("verificador-hmac");

        // MongoDB no encuentra un documento que todavía
        // cumpla las condiciones de emisión.
        Optional<String> resultado = servicio.prepararCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.VINCULACION_TOTP);

        assertTrue(resultado.isEmpty());
    }

    @Test
    void debeRechazarProcesoInexistente() {
        Optional<String> resultado = servicio.prepararCodigoCorreo(
                TOKEN,
                FinalidadCodigoCorreo.TERCER_FACTOR);

        assertTrue(resultado.isEmpty());

        verifyNoInteractions(
                codigoCorreoService,
                mongoTemplate);
    }

    private void prepararProceso(EstadoAutenticacion estado) {
        when(repositorio.findByHashTokenProceso(anyString()))
                .thenReturn(Optional.of(crearProceso(estado)));
    }

    private AutenticacionPendiente crearProceso(
            EstadoAutenticacion estado) {

        Instant ahora = Instant.now();

        return new AutenticacionPendiente(
                USUARIO_ID,
                HASH_PROCESO,
                estado,
                ahora,
                ahora.plusSeconds(600));
    }
}
