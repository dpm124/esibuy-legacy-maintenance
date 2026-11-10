package esibuy.identidad.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.AutenticacionPendiente;

/**
 * Acceso a los procesos temporales de autenticación multifactor.
 */
public interface AutenticacionPendienteRepository
        extends MongoRepository<AutenticacionPendiente, String> {

    /**
     * Localiza un proceso mediante el hash de su token temporal.
     *
     * @param hashTokenProceso hash del token proporcionado
     * @return proceso encontrado, si existe
     */
    Optional<AutenticacionPendiente> findByHashTokenProceso(
            String hashTokenProceso);


     /**
      * HU-06: elimina todos los procesos MFA pendientes
      *  asociados a un usuario.
      *  
      * Impide continuar autenticaciones iniciadas antes
      * del restablecimiento de contraseña.
      * 
      *  @param usuarioId identificador del usuario
      */
     void deleteByUsuarioId(String usuarioId);

}