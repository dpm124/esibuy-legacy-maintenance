package esibuy.security.correo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.core.env.PropertiesPropertySource;
import org.springframework.core.io.support.PropertiesLoaderUtils;
import org.springframework.mock.env.MockEnvironment;

class ConfiguracionSmtpTest {

    @Test
    void usaRemitenteConfiguradoIndependienteDelUsuarioSmtp() throws IOException {
        MockEnvironment entorno = crearEntorno()
                .withProperty("ESIBUY_SMTP_USERNAME", "usuario-smtp@example.test")
                .withProperty("ESIBUY_SMTP_FROM", "remitente@example.test");

        assertEquals("remitente@example.test", entorno.resolveRequiredPlaceholders("${ESIBUY_MAIL_FROM}"));
    }

    @Test
    void usaUsuarioSmtpComoRemitenteSiNoSeConfiguraOtro() throws IOException {
        MockEnvironment entorno = crearEntorno()
                .withProperty("ESIBUY_SMTP_USERNAME", "remitente@example.test");

        assertEquals("remitente@example.test", entorno.resolveRequiredPlaceholders("${ESIBUY_MAIL_FROM}"));
    }

    private MockEnvironment crearEntorno() throws IOException {
        Properties propiedades = PropertiesLoaderUtils.loadAllProperties("application-smtp.properties");
        MockEnvironment entorno = new MockEnvironment();
        entorno.getPropertySources().addLast(new PropertiesPropertySource("smtp", propiedades));
        return entorno;
    }
}
