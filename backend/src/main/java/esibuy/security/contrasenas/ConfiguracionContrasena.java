package esibuy.security.contrasenas;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
public class ConfiguracionContrasena {

    /**
     * Qué: Configura el codificador de contraseñas.
     * Para qué: Proporcionar a la aplicación un mecanismo para almacenar y verificar contraseñas.
     * Cómo: Registra un PasswordEncoder basado en BCrypt.
     */
    @Bean("passwordEncoder")
    public PasswordEncoder codificadorContrasena(
            @Value("${ESIBUY_PASSWORD_PEPPER:}") String pepper) {
        return new BCryptConPepperPasswordEncoder(pepper);
    }
}
