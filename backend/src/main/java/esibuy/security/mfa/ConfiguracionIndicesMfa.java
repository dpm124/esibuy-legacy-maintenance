
package esibuy.security.mfa;

import java.time.Duration;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.ContadorIntentosAutenticacion;
import esibuy.identidad.model.RecuperacionContrasena;

/**
 * Garantiza los índices necesarios para la seguridad
 * y persistencia de la autenticación multifactor.
 *
 * Los índices se comprueban al iniciar la aplicación.
 * Si alguno no puede crearse, el arranque falla.
 */
@Configuration
public class ConfiguracionIndicesMfa {

    /**
     * Qué: Prepara los índices de autenticación y recuperación al arrancar.
     * Para qué: Aplicar unicidad y caducidad en los documentos correspondientes.
     * Cómo: Registra un ApplicationRunner que crea los índices de MongoDB necesarios.
     */
    @Bean
    public ApplicationRunner configurarIndicesMfa(
            MongoTemplate mongoTemplate) {

        return argumentos -> {

            // Impedir tokens temporales duplicados.
            mongoTemplate.indexOps(AutenticacionPendiente.class)
                    .createIndex(new Index()
                            .on("hashTokenProceso", Sort.Direction.ASC)
                            .unique());

            // Eliminar procesos temporales después de caducar.
            mongoTemplate.indexOps(AutenticacionPendiente.class)
                    .createIndex(new Index()
                            .on("fechaExpiracion", Sort.Direction.ASC)
                            .expire(Duration.ZERO));

            // Una sola configuración TOTP por usuario.
            mongoTemplate.indexOps(ConfiguracionTotp.class)
                    .createIndex(new Index()
                            .on("usuarioId", Sort.Direction.ASC)
                            .unique());

            mongoTemplate.indexOps(ContadorIntentosAutenticacion.class)
                    .createIndex(new Index()
                            .on("fechaEliminacion", Sort.Direction.ASC)
                            .expire(Duration.ZERO));

            mongoTemplate.indexOps(RecuperacionContrasena.class)
                    .createIndex(new Index()
                            .on("usuarioId", Sort.Direction.ASC));
            mongoTemplate.indexOps(RecuperacionContrasena.class)
                    .createIndex(new Index()
                            .on("hashToken", Sort.Direction.ASC)
                            .unique());
            mongoTemplate.indexOps(RecuperacionContrasena.class)
                    .createIndex(new Index()
                            .on("fechaExpiracion", Sort.Direction.ASC)
                            .expire(Duration.ZERO));
        };
    }
}
