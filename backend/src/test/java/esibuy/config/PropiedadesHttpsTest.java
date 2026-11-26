package esibuy.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

/**
 * HDU 399 / Tarea 403: la configuración de HTTPS (perfil "https") y de cabeceras no puede romperse sin que se note.
 * Se lee el fichero tal cual, sin arrancar Spring ni necesitar el certificado de nadie.
 */
class PropiedadesHttpsTest {

    private static Properties cargar(String fichero) throws IOException {
        return PropertiesLoaderUtils.loadProperties(new ClassPathResource(fichero));
    }

    @Test
    void elPerfilHttpsActivaSslConUnCertificadoPkcs12QueNoEstaEnElRepositorio() throws IOException {
        Properties https = cargar("application-https.properties");

        assertThat(https.getProperty("server.ssl.enabled")).isEqualTo("true");
        assertThat(https.getProperty("server.ssl.key-store-type")).isEqualTo("PKCS12");
        assertThat(https.getProperty("server.ssl.key-store")).contains("certs/localhost.p12");
    }

    @Test
    void laContrasenaDelCertificadoSoloSeLeeDeUnaVariableDeEntorno() throws IOException {
        String contrasena = cargar("application-https.properties").getProperty("server.ssl.key-store-password");

        assertThat(contrasena).isEqualTo("${ESIBUY_SSL_KEYSTORE_PASSWORD}");
    }

    @Test
    void elPerfilHttpsRedirigeElPuertoHttpYAcortaHstsParaNoFijarLocalhostUnAnio() throws IOException {
        Properties https = cargar("application-https.properties");

        assertThat(https.getProperty("esibuy.https.redirigir-http")).isEqualTo("true");
        assertThat(https.getProperty("esibuy.https.puerto-http")).contains("8080");
        assertThat(https.getProperty("esibuy.seguridad.hsts-max-age")).contains("300");
    }

    @Test
    void sinElPerfilHttpsNoSeActivaNiSslNiLaRedireccionParaNoRomperRenderNiLosTests() throws IOException {
        Properties base = cargar("application.properties");

        assertThat(base.getProperty("server.ssl.enabled")).isNull();
        assertThat(base.getProperty("esibuy.https.redirigir-http")).isNull();
    }

    @Test
    void laConfiguracionBaseEnviaHstsUnAnioYLeeElEsquemaDelProxy() throws IOException {
        Properties base = cargar("application.properties");

        assertThat(base.getProperty("esibuy.seguridad.hsts-max-age")).contains("31536000");
        assertThat(base.getProperty("server.forward-headers-strategy")).isEqualTo("native");
    }

    @Test
    void elFrontendLocalPorHttpsEstaPermitidoPorCors() throws IOException {
        String origenes = cargar("application.properties").getProperty("esibuy.cors.allowed-origin");

        assertThat(origenes).contains("https://localhost:4200").contains("https://proyecto-integrado-b729a.web.app");
    }
}
