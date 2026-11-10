
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;

import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Comprueba la transición entre la confirmación inicial
 * del correo y el tercer factor de autenticación.
 *
 * Utiliza MongoDB real y una base de datos aislada.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion",
        "ESIBUY_OTP_HMAC_KEY=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8="
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class AutenticacionPendienteTercerFactorIntegracionTest {

    private static final String BASE_PRUEBA =
            "esibuy_mfa_integracion";

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private AutenticacionPendienteService procesos;

    @Autowired
    private AutenticacionPendienteRepository repositorio;

    private String tokenProceso;
    private String idProceso;

    @BeforeEach
    void preparar() {
        assertEquals(
                BASE_PRUEBA,
                mongoTemplate.getDb().getName());

        String usuarioId = new ObjectId().toHexString();

        ProcesoAutenticacionCreado creado =
                procesos.iniciarProceso(
                        usuarioId,
                        EstadoAutenticacion
                                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE);

        tokenProceso = creado.tokenProceso();

        idProceso = procesos.buscarProcesoVigente(tokenProceso)
                .orElseThrow()
                .getId();
    }

    @Test
    void debeCompletarAmbasVerificacionesDeCorreo() {

        // Primera verificación: confirmar el correo
        // antes de configurar TOTP.
        String codigoInicial = procesos.prepararCodigoCorreo(
                tokenProceso,
                FinalidadCodigoCorreo.VINCULACION_TOTP
        ).orElseThrow();

        assertTrue(procesos.validarYConsumirCodigoCorreo(
                tokenProceso,
                FinalidadCodigoCorreo.VINCULACION_TOTP,
                codigoInicial));

        assertEquals(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                consultarProceso().getEstado());

        // Simulamos únicamente que la vinculación TOTP
        // se ha completado correctamente.
        simularTotpVerificado();

        // Transición hacia el tercer factor.
        assertTrue(procesos.iniciarTercerFactor(tokenProceso));

        assertEquals(
                EstadoAutenticacion.TERCER_FACTOR_PENDIENTE,
                consultarProceso().getEstado());

        // Debe poder generarse otro OTP en el mismo proceso.
        Optional<String> segundoCodigo =
                procesos.prepararCodigoCorreo(
                        tokenProceso,
                        FinalidadCodigoCorreo.TERCER_FACTOR);

        assertTrue(segundoCodigo.isPresent());

        // No permitimos emitir otro código sin consumir
        // o invalidar previamente el actual.
        assertTrue(procesos.prepararCodigoCorreo(
                tokenProceso,
                FinalidadCodigoCorreo.TERCER_FACTOR
        ).isEmpty());

        // Confirmamos el nuevo código.
        assertTrue(procesos.validarYConsumirCodigoCorreo(
                tokenProceso,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                segundoCodigo.orElseThrow()));

        assertEquals(
                EstadoAutenticacion.TERCER_FACTOR_VERIFICADO,
                consultarProceso().getEstado());

        // El código no puede reutilizarse.
        assertFalse(procesos.validarYConsumirCodigoCorreo(
                tokenProceso,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                segundoCodigo.orElseThrow()));
    }

    @Test
    void debeImpedirSaltarDirectamenteAlTercerFactor() {

        assertFalse(procesos.iniciarTercerFactor(tokenProceso));

        assertEquals(
                EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE,
                consultarProceso().getEstado());

        assertTrue(procesos.prepararCodigoCorreo(
                tokenProceso,
                FinalidadCodigoCorreo.TERCER_FACTOR
        ).isEmpty());
    }

    /**
     * Prepara exclusivamente el estado de prueba.
     *
     * La vinculación TOTP real ya dispone de sus
     * propias pruebas de integración.
     */
    private void simularTotpVerificado() {

        Query consulta = Query.query(
                Criteria.where("id")
                        .is(idProceso)
                        .and("estado")
                        .is(EstadoAutenticacion
                                .CONFIGURACION_TOTP_PENDIENTE));

        Update actualizacion = new Update()
                .set("estado",
                        EstadoAutenticacion
                                .SEGUNDO_FACTOR_VERIFICADO);

        assertEquals(1,
                mongoTemplate.updateFirst(
                        consulta,
                        actualizacion,
                        AutenticacionPendiente.class)
                        .getModifiedCount());
    }

    private AutenticacionPendiente consultarProceso() {
        return repositorio.findById(idProceso).orElseThrow();
    }

    @AfterEach
    void limpiar() {
        if (idProceso != null) {
            repositorio.deleteById(idProceso);
        }
    }
}
