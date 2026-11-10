package esibuy.config;

import java.util.Arrays;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Permite que los frontends autorizados llamen a la API.
 * Spring Security usa este mismo bean (ConfiguracionSeguridad → cors), así que hay una única
 * configuración de CORS para toda la aplicación.
 */
@Configuration
public class CorsConfig {

    private final String allowedOrigin;

    public CorsConfig(@Value("${esibuy.cors.allowed-origin}") String allowedOrigin) {
        this.allowedOrigin = allowedOrigin;
    }

    /**
     * Qué: Crea la configuración CORS de la API.
     * Para qué: Permitir peticiones de los frontends autorizados.
     * Cómo: Separa los orígenes configurados, habilita métodos y credenciales
     * y aplica la configuración a las rutas de la API.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuracion = new CorsConfiguration();
                configuracion.setAllowedOrigins(
                Arrays.stream(allowedOrigin.split(","))
                        .map(String::trim)
                        .filter(origen -> !origen.isEmpty())
                        .toList());
        configuracion.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuracion.setAllowedHeaders(List.of("*"));
        configuracion.setAllowCredentials(true);
        configuracion.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource origen = new UrlBasedCorsConfigurationSource();
        origen.registerCorsConfiguration("/api/**", configuracion);
        return origen;
    }
}
