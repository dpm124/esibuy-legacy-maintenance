package esibuy.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;

class CorsConfigTest {

    @Test
    void permiteFrontendLocalYFirebaseConCredenciales() {
        CorsConfigurationSource source = new CorsConfig(
                "http://localhost:4200,https://proyecto-integrado-b729a.web.app"
        ).corsConfigurationSource();

        CorsConfiguration configuracion = source.getCorsConfiguration(
                new MockHttpServletRequest("GET", "/api/categorias/publicas")
        );

        assertThat(configuracion).isNotNull();
        assertThat(configuracion.getAllowedOrigins()).containsExactly(
                "http://localhost:4200",
                "https://proyecto-integrado-b729a.web.app"
        );
        assertThat(configuracion.getAllowCredentials()).isTrue();
    }

    @Test
    void noAplicaCorsAFueraDeLaApi() {
        CorsConfigurationSource source = new CorsConfig(
                "http://localhost:4200,https://proyecto-integrado-b729a.web.app"
        ).corsConfigurationSource();

        assertThat(source.getCorsConfiguration(
                new MockHttpServletRequest("GET", "/actuator/health")
        )).isNull();
    }
}
