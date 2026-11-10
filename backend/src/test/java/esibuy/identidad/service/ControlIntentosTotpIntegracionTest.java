
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import esibuy.identidad.service.ControlIntentosAutenticacionService.Factor;

/**
 * Comprueba los límites TOTP con MongoDB real.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_MONGO_IT",
        matches = "true"
)
class ControlIntentosTotpIntegracionTest {

    @Autowired
    private ControlIntentosAutenticacionService controlIntentos;

    @Autowired
    @Qualifier("mfaMongoTransactionManager")
    private PlatformTransactionManager gestorTransacciones;

    @Test
    void debeRechazarSextoIntentoTotpPorCuenta() {
        String usuarioId = UUID.randomUUID().toString();

        for (int intento = 0; intento < 5; intento++) {
            assertTrue(controlIntentos.permitirIntento(
                    Factor.TOTP, usuarioId));
        }

        assertFalse(controlIntentos.permitirIntento(
                Factor.TOTP, usuarioId));
    }

    @Test
    void debeConservarIntentoTrasRollback() {
        String usuarioId = UUID.randomUUID().toString();

        TransactionTemplate transaccion =
                new TransactionTemplate(gestorTransacciones);

        transaccion.executeWithoutResult(estado -> {
            assertTrue(controlIntentos.permitirIntento(
                    Factor.TOTP, usuarioId));

            // Simulamos un rollback de la operación MFA.
            estado.setRollbackOnly();
        });

        // El intento anterior debe seguir contabilizado.
        for (int intento = 0; intento < 4; intento++) {
            assertTrue(controlIntentos.permitirIntento(
                    Factor.TOTP, usuarioId));
        }

        assertFalse(controlIntentos.permitirIntento(
                Factor.TOTP, usuarioId));
    }


        @Test
        void debeRechazarSextoIntentoDeContrasenaPorCuenta() {
        String correo = "usuario-" + UUID.randomUUID() + "@ejemplo.test";

        for (int intento = 0; intento < 5; intento++) {
                assertTrue(controlIntentos.permitirIntento(
                        Factor.CONTRASENA, correo));
        }

        assertFalse(controlIntentos.permitirIntento(
                Factor.CONTRASENA, correo));
        }

        @Test
        void debeRechazarIntentoVeintiunoDesdeMismaIp() {
        String ip = "ip-prueba-" + UUID.randomUUID();

        for (int intento = 0; intento < 20; intento++) {
                assertTrue(controlIntentos.permitirIntento(
                        Factor.CONTRASENA_IP, ip));
        }

        assertFalse(controlIntentos.permitirIntento(
                Factor.CONTRASENA_IP, ip));
        }

}
