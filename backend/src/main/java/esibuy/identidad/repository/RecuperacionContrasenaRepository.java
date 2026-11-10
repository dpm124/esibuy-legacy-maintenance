
package esibuy.identidad.repository;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.RecuperacionContrasena;

/**
 * Repositorio de solicitudes de recuperación
 * de contraseña (HU-06).
 *
 * Gestiona la persistencia de los tokens temporales
 * y permite invalidar las solicitudes de un usuario.
 */
public interface RecuperacionContrasenaRepository
        extends MongoRepository<RecuperacionContrasena, String> {

    /**
     * Elimina todas las solicitudes de recuperación
     * asociadas a un usuario.
     *
     * Se utiliza para invalidar enlaces anteriores
     * cuando se restablece la contraseña.
     *
     * @param usuarioId identificador del usuario
     */
    void deleteByUsuarioId(String usuarioId);
}
