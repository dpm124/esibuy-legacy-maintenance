
package esibuy.security.correo;

import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Comprueba el envío real de correo mediante SMTP.
 *
 * Se ejecuta solo cuando se habilita expresamente
 * la variable ESIBUY_RUN_SMTP_IT.
 */
@SpringBootTest(properties = {
        "spring.mongodb.database=esibuy_mfa_integracion"
})
@ActiveProfiles("smtp")
@EnabledIfEnvironmentVariable(
        named = "ESIBUY_RUN_SMTP_IT",
        matches = "true"
)
class CorreoSmtpIntegracionTest {

    @Autowired
    private CorreoService correos;

    @Value("${ESIBUY_SMTP_TEST_TO:}")
    private String destinatarioPrueba;

    @Test
    void debeEnviarCorreoReal() {
        assertFalse(
                destinatarioPrueba.isBlank(),
                "Falta ESIBUY_SMTP_TEST_TO");

        correos.enviarCodigoAutenticacion(
                destinatarioPrueba,
                "000000");
    }
}
