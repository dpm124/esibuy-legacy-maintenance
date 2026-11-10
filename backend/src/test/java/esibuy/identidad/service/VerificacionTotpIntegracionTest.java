
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.OptionalLong;

import org.bson.Document;
import org.bson.types.ObjectId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import com.mongodb.client.result.UpdateResult;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.security.mfa.CifradoTotpService;
import esibuy.security.mfa.TotpService;

/**
 * Pruebas de integración de la verificación TOTP.
 *
 * Comprueba la prevención de reutilización y el rollback
 * utilizando una base MongoDB independiente.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class VerificacionTotpIntegracionTest {

    private static final String BASE_PRUEBA =
            "esibuy_mfa_integracion";

    private static final String COLECCION_TOTP =
            "configuraciones_totp";

    private static final String CODIGO = "123456";
    private static final String SECRETO = "secreto-prueba";
    private static final long PERIODO = 100L;

    @MockitoSpyBean
    private MongoTemplate mongoTemplate;

    @Autowired
    private AutenticacionPendienteService procesos;

    @Autowired
    private AutenticacionPendienteRepository repositorio;

    @Autowired
    private VerificacionTotpService verificacion;

    @MockitoBean
    private TotpService totpService;

    @MockitoBean
    private CifradoTotpService cifradoTotpService;

    private String usuarioId;

    private final List<String> idsProcesos =
            new ArrayList<>();

    @BeforeEach
    void preparar() {
        assertEquals(
                BASE_PRUEBA,
                mongoTemplate.getDb().getName());

        usuarioId = new ObjectId().toHexString();

        Instant ahora = Instant.now();

        // Configuración TOTP activa, guardada en MongoDB real.
        mongoTemplate.getCollection(COLECCION_TOTP)
                .insertOne(new Document()
                        .append("usuarioId", new ObjectId(usuarioId))
                        .append("secretoCifrado", "cifrado-prueba")
                        .append("vectorInicializacion", "vector-prueba")
                        .append("fechaCreacion",
                                Date.from(ahora.minusSeconds(120)))
                        .append("fechaExpiracionConfiguracion",
                                Date.from(ahora.plusSeconds(600)))
                        .append("fechaActivacion",
                                Date.from(ahora.minusSeconds(60)))
                        .append("ultimoPeriodoAceptado", null));
    }

    @Test
    void debeImpedirReutilizarPeriodoEntreDosProcesos() {
        prepararValidacionTotp();

        String primerToken = crearProceso();

        assertTrue(verificacion.verificarSegundoFactor(
                primerToken, CODIGO));

        assertEquals(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO,
                consultarProceso(primerToken).getEstado());

        assertEquals(PERIODO, consultarUltimoPeriodo());

        // El mismo usuario inicia otro proceso de acceso.
        String segundoToken = crearProceso();

        // Aunque el código siga siendo matemáticamente
        // válido, el periodo ya está utilizado.
        assertFalse(verificacion.verificarSegundoFactor(
                segundoToken, CODIGO));

        assertEquals(
                EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE,
                consultarProceso(segundoToken).getEstado());

        assertEquals(
                1,
                consultarProceso(segundoToken).getIntentosFallidos());

        assertEquals(PERIODO, consultarUltimoPeriodo());
    }

    @Test
    void debeRevertirPeriodoSiFallaActualizacionProceso() {
        prepararValidacionTotp();

        String token = crearProceso();

        // Forzamos el fallo únicamente al actualizar
        // el documento del proceso MFA.
        doReturn(UpdateResult.acknowledged(0, 0L, null))
                .when(mongoTemplate)
                .updateFirst(
                        any(Query.class),
                        any(Update.class),
                        eq(AutenticacionPendiente.class));

        assertThrows(
                IllegalStateException.class,
                () -> verificacion.verificarSegundoFactor(
                        token, CODIGO));

        // El proceso permanece pendiente.
        assertEquals(
                EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE,
                consultarProceso(token).getEstado());

        // MongoDB también revierte la reserva del periodo.
        assertNull(consultarConfiguracion()
                .get("ultimoPeriodoAceptado"));
    }

    private void prepararValidacionTotp() {
        when(cifradoTotpService.descifrar(
                usuarioId,
                "cifrado-prueba",
                "vector-prueba"))
                .thenReturn(SECRETO);

        when(totpService.buscarPeriodoValido(
                eq(SECRETO),
                eq(CODIGO),
                any(Instant.class)))
                .thenReturn(OptionalLong.of(PERIODO));
    }

    private String crearProceso() {
        ProcesoAutenticacionCreado creado =
                procesos.iniciarProceso(
                        usuarioId,
                        EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        String token = creado.tokenProceso();

        idsProcesos.add(procesos
                .buscarProcesoVigente(token)
                .orElseThrow()
                .getId());

        return token;
    }

    private AutenticacionPendiente consultarProceso(
            String token) {

        return procesos.buscarProcesoVigente(token)
                .orElseThrow();
    }

    private long consultarUltimoPeriodo() {
        Number periodo = (Number) consultarConfiguracion()
                .get("ultimoPeriodoAceptado");

        return java.util.Objects.requireNonNull(periodo)
                .longValue();
    }

    private Document consultarConfiguracion() {
        Document documento = mongoTemplate
                .getCollection(COLECCION_TOTP)
                .find(new Document(
                        "usuarioId", new ObjectId(usuarioId)))
                .first();

        return java.util.Objects.requireNonNull(documento);
    }

    @AfterEach
    void limpiar() {
        if (!BASE_PRUEBA.equals(
                mongoTemplate.getDb().getName())) {
            return;
        }

        for (String id : idsProcesos) {
            repositorio.deleteById(id);
        }

        if (usuarioId != null) {
            mongoTemplate.getCollection(COLECCION_TOTP)
                    .deleteMany(new Document(
                            "usuarioId", new ObjectId(usuarioId)));
        }
    }
}

