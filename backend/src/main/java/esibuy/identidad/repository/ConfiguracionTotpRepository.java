
package esibuy.identidad.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.ConfiguracionTotp;

/**
 * Repositorio de configuraciones del segundo factor TOTP.
 */
public interface ConfiguracionTotpRepository
        extends MongoRepository<ConfiguracionTotp, String> {

    /**
     * Busca la configuración TOTP asociada a un usuario.
     *
     * @param usuarioId identificador del usuario
     * @return configuración encontrada, si existe
     */
    Optional<ConfiguracionTotp> findByUsuarioId(String usuarioId);
}
