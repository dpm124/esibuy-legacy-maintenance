package esibuy.config;

import org.apache.catalina.connector.Connector;
import org.apache.tomcat.util.descriptor.web.SecurityCollection;
import org.apache.tomcat.util.descriptor.web.SecurityConstraint;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.tomcat.servlet.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * HDU 399 / Tarea 400: acceso por HTTP redirigido a HTTPS en el servidor local.
 *
 * Solo se activa con el perfil "https" (esibuy.https.redirigir-http=true). En Render y en los tests no hace nada:
 * allí el HTTPS lo termina el proveedor y el servidor recibe HTTP por dentro.
 */
@Configuration
@ConditionalOnProperty(name = "esibuy.https.redirigir-http", havingValue = "true")
public class RedireccionHttpAHttps {

    private static final String PATRON_TODAS_LAS_RUTAS = "/*";
    private static final String GARANTIA_CONFIDENCIAL = "CONFIDENTIAL";

    /**
     * Qué: Abre un segundo puerto HTTP que no sirve nada y solo redirige.
     * Para qué: Que quien escriba http://localhost:8080 acabe en https://localhost:8081 sin llegar a enviar datos en claro a la API.
     * Cómo: Añade un conector HTTP a Tomcat con el puerto HTTPS como puerto de redirección y marca todas las rutas
     * como confidenciales: Tomcat responde 302 hacia HTTPS a cualquier petición que llegue sin cifrar.
     */
    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> redireccionHttpAHttpsCustomizer(
            @Value("${esibuy.https.puerto-http:8080}") int puertoHttp,
            @Value("${server.port}") int puertoHttps) {
        return fabrica -> {
            fabrica.addAdditionalConnectors(conectorHttp(puertoHttp, puertoHttps));
            fabrica.addContextCustomizers(contexto -> {
                SecurityCollection todasLasRutas = new SecurityCollection();
                todasLasRutas.addPattern(PATRON_TODAS_LAS_RUTAS);
                SecurityConstraint restriccion = new SecurityConstraint();
                restriccion.setUserConstraint(GARANTIA_CONFIDENCIAL);
                restriccion.addCollection(todasLasRutas);
                contexto.addConstraint(restriccion);
            });
        };
    }

    private static Connector conectorHttp(int puertoHttp, int puertoHttps) {
        Connector conector = new Connector(TomcatServletWebServerFactory.DEFAULT_PROTOCOL);
        conector.setScheme("http");
        conector.setSecure(false);
        conector.setPort(puertoHttp);
        conector.setRedirectPort(puertoHttps);
        return conector;
    }
}
