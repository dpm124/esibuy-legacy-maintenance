package esibuy.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.apache.catalina.core.StandardContext;
import org.apache.tomcat.util.descriptor.web.SecurityConstraint;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;

/**
 * HDU 399 / Tarea 403: el acceso por HTTP se redirige a HTTPS solo cuando el perfil "https" lo pide.
 */
class RedireccionHttpAHttpsTest {

    private static final int PUERTO_HTTP = 8080;
    private static final int PUERTO_HTTPS = 8443;

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(RedireccionHttpAHttps.class)
            .withPropertyValues("server.port=" + PUERTO_HTTPS);

    @Test
    void conElPerfilHttpsSeAnadeUnConectorHttpQueRedirigeAlPuertoHttps() {
        TomcatServletWebServerFactory fabrica = new TomcatServletWebServerFactory();

        new RedireccionHttpAHttps().redireccionHttpAHttpsCustomizer(PUERTO_HTTP, PUERTO_HTTPS).customize(fabrica);

        assertThat(fabrica.getAdditionalConnectors()).singleElement().satisfies(conector -> {
            assertThat(conector.getPort()).isEqualTo(PUERTO_HTTP);
            assertThat(conector.getRedirectPort()).isEqualTo(PUERTO_HTTPS);
            assertThat(conector.getScheme()).isEqualTo("http");
            assertThat(conector.getSecure()).isFalse();
        });
    }

    @Test
    void todasLasRutasSeMarcanComoConfidencialesParaQueTomcatRedirija() {
        TomcatServletWebServerFactory fabrica = new TomcatServletWebServerFactory();
        new RedireccionHttpAHttps().redireccionHttpAHttpsCustomizer(PUERTO_HTTP, PUERTO_HTTPS).customize(fabrica);
        StandardContext tomcatContexto = new StandardContext();

        fabrica.getContextCustomizers().forEach(personalizador -> personalizador.customize(tomcatContexto));

        SecurityConstraint[] restricciones = tomcatContexto.findConstraints();
        assertThat(restricciones).hasSize(1);
        assertThat(restricciones[0].getUserConstraint()).isEqualTo("CONFIDENTIAL");
        assertThat(restricciones[0].findCollections()).singleElement()
                .satisfies(coleccion -> assertThat(coleccion.findPatterns()).containsExactly("/*"));
    }

    @Test
    void sinLaPropiedadDelPerfilHttpsNoSeCreaLaRedireccion() {
        contexto.run(ctx -> assertThat(ctx).doesNotHaveBean(WebServerFactoryCustomizer.class));
    }

    @Test
    void conLaPropiedadDelPerfilHttpsSeCreaLaRedireccion() {
        contexto.withPropertyValues("esibuy.https.redirigir-http=true", "esibuy.https.puerto-http=" + PUERTO_HTTP)
                .run(ctx -> assertThat(ctx).hasSingleBean(WebServerFactoryCustomizer.class));
    }
}
