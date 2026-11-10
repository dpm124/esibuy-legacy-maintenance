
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

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import com.mongodb.client.result.UpdateResult;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.AutenticacionPendienteRepository;
import esibuy.security.correo.CodigoCorreoService;

/**
 * Pruebas de transición al tercer factor MFA.
 */
@ExtendWith(MockitoExtension.class)
class AutenticacionPendienteTercerFactorTest {

    private static final String TOKEN = "token-prueba";
    private static final String HASH = "a".repeat(64);
    private static final String USUARIO_ID = "usuario-prueba";

    @Mock
    private MongoTemplate mongoTemplate;

    @Mock
    private CodigoCorreoService codigoCorreoService;

    @Mock
    private AutenticacionPendienteRepository repositorio;

    private AutenticacionPendienteService servicio;

    @BeforeEach
    void preparar() {
        servicio = new AutenticacionPendienteService(
                mongoTemplate,
                codigoCorreoService,
                repositorio);
    }

    @Test
    void debePrepararElTercerFactor() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO);

        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(1, 1L, null));

        assertTrue(servicio.iniciarTercerFactor(TOKEN));

        ArgumentCaptor<Update> captor =
                ArgumentCaptor.forClass(Update.class);

        verify(mongoTemplate).updateFirst(
                any(Query.class),
                captor.capture(),
                eq(AutenticacionPendiente.class));

        Document cambios = captor.getValue().getUpdateObject();
        Document valores = cambios.get("$set", Document.class);
        Document eliminados = cambios.get("$unset", Document.class);

        assertEquals(
                EstadoAutenticacion.TERCER_FACTOR_PENDIENTE,
                valores.get("estado"));

        assertEquals(false, valores.get("codigoCorreoConsumido"));
        assertNotNull(valores.get("fechaExpiracion"));

        assertTrue(
                eliminados.containsKey("verificadorCodigoCorreo"));

        assertTrue(
                eliminados.containsKey("fechaExpiracionCodigoCorreo"));

        // El contador de intentos no debe reiniciarse.
        assertFalse(cambios.containsKey("$inc"));
        assertFalse(valores.containsKey("intentosFallidos"));
    }

    @Test
    void debeRechazarEstadoIncorrecto() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE);

        assertFalse(servicio.iniciarTercerFactor(TOKEN));

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void debeRechazarProcesoInexistente() {
        assertFalse(servicio.iniciarTercerFactor(TOKEN));

        verifyNoInteractions(mongoTemplate);
    }

    @Test
    void debeRechazarTransicionConcurrente() {
        prepararProceso(
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO);

        when(mongoTemplate.updateFirst(
                any(Query.class),
                any(Update.class),
                eq(AutenticacionPendiente.class)))
                .thenReturn(UpdateResult.acknowledged(0, 0L, null));

        assertFalse(servicio.iniciarTercerFactor(TOKEN));
    }

    private void prepararProceso(EstadoAutenticacion estado) {
        Instant ahora = Instant.now();

        AutenticacionPendiente proceso =
                new AutenticacionPendiente(
                        USUARIO_ID,
                        HASH,
                        estado,
                        ahora,
                        ahora.plusSeconds(600));

        when(repositorio.findByHashTokenProceso(anyString()))
                .thenReturn(Optional.of(proceso));
    }
}
