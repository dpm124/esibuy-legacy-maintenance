
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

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
 * Verifica el consumo real de OTP sobre MongoDB.
 *
 * Utiliza una base independiente y una clave HMAC
 * reservada exclusivamente para pruebas.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion",
        "ESIBUY_OTP_HMAC_KEY=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8="
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class AutenticacionPendienteCorreoIntegracionTest {

    private static final String BASE_PRUEBA =
            "esibuy_mfa_integracion";

    private static final FinalidadCodigoCorreo FINALIDAD =
            FinalidadCodigoCorreo.VINCULACION_TOTP;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private AutenticacionPendienteService servicio;

    @Autowired
    private AutenticacionPendienteRepository repositorio;

    private String tokenProceso;
    private String idProceso;
    private String codigo;

    @BeforeEach
    void preparar() {
        assertEquals(
                BASE_PRUEBA,
                mongoTemplate.getDb().getName());

        String usuarioId = new ObjectId().toHexString();

        ProcesoAutenticacionCreado proceso =
                servicio.iniciarProceso(
                        usuarioId,
                        EstadoAutenticacion
                                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE);

        tokenProceso = proceso.tokenProceso();

        idProceso = servicio.buscarProcesoVigente(tokenProceso)
                .orElseThrow()
                .getId();

        codigo = servicio.prepararCodigoCorreo(
                tokenProceso, FINALIDAD).orElseThrow();
    }

    @Test
    void debeConsumirElCodigoUnaSolaVez() {
        assertTrue(verificar(codigo));

        assertFalse(verificar(codigo));

        assertEquals(
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                consultarProceso().getEstado());
    }

    @Test
    void codigoNuevoInvalidaElAnterior() {
        String codigoAnterior = codigo;
        String codigoNuevo;
        do {
            codigoNuevo = servicio.prepararCodigoCorreo(
                    tokenProceso, FINALIDAD).orElseThrow();
        } while (codigoNuevo.equals(codigoAnterior));

        assertFalse(verificar(codigoAnterior));
        assertTrue(verificar(codigoNuevo));
    }

    @Test
    void debeBloquearTrasCincoIntentosFallidos() {
        String incorrecto = codigo.equals("000000")
                ? "000001"
                : "000000";

        for (int intento = 0; intento < 5; intento++) {
            assertFalse(verificar(incorrecto));
        }

        assertEquals(
                5,
                consultarProceso().getIntentosFallidos());

        // El código auténtico también debe ser rechazado.
        assertFalse(verificar(codigo));

        assertEquals(
                EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE,
                consultarProceso().getEstado());
    }

    @Test
    void debeRechazarCodigoCaducado() {
        Query consulta = Query.query(
                Criteria.where("id").is(idProceso));

        Update actualizacion = new Update()
                .set("fechaExpiracionCodigoCorreo",
                        Instant.now().minusSeconds(10));

        assertEquals(
                1,
                mongoTemplate.updateFirst(
                        consulta,
                        actualizacion,
                        AutenticacionPendiente.class)
                        .getMatchedCount());

        assertFalse(verificar(codigo));

        assertEquals(
                EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE,
                consultarProceso().getEstado());
    }

    @Test
    void soloUnaPeticionConcurrentePuedeConsumirCodigo()
            throws Exception {

        int cantidadPeticiones = 6;

        ExecutorService ejecutor =
                Executors.newFixedThreadPool(cantidadPeticiones);

        CountDownLatch inicio = new CountDownLatch(1);

        List<Future<Boolean>> resultados = new ArrayList<>();

        try {
            for (int i = 0; i < cantidadPeticiones; i++) {
                resultados.add(ejecutor.submit(() -> {
                    inicio.await();
                    return verificar(codigo);
                }));
            }

            inicio.countDown();

            int aceptadas = 0;

            for (Future<Boolean> resultado : resultados) {
                if (resultado.get(15, TimeUnit.SECONDS)) {
                    aceptadas++;
                }
            }

            assertEquals(
                    1,
                    aceptadas,
                    "Solo una petición debe consumir el OTP");

            assertEquals(
                    EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                    consultarProceso().getEstado());

        } finally {
            inicio.countDown();
            ejecutor.shutdownNow();
        }
    }

    private boolean verificar(String codigoIntroducido) {
        return servicio.validarYConsumirCodigoCorreo(
                tokenProceso,
                FINALIDAD,
                codigoIntroducido);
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
