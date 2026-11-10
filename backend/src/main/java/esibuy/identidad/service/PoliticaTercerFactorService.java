
package esibuy.identidad.service;

import org.springframework.stereotype.Service;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;

/**
 * Define cuándo debe exigirse el tercer factor de
 * autenticación mediante un código por correo.
 *
 * Los administradores siempre deben completarlo.
 * Los demás usuarios pueden habilitarlo voluntariamente.
 */
@Service
public class PoliticaTercerFactorService {

    /**
     * Qué: Determina si un usuario debe verificar un OTP por correo.
     * Para qué: Aplicar la política del tercer factor durante el inicio de sesión.
     * Cómo: Exige un usuario activo con rol, obliga a los administradores y
     * consulta la opción habilitada para los demás usuarios.
     *
     * @param usuario usuario que está autenticándose
     * @return true cuando debe exigirse el tercer factor
     */
    public boolean requiereTercerFactor(Usuario usuario) {

        if (usuario == null
                || usuario.getEstado() != EstadoUsuario.ACTIVO
                || usuario.getRol() == null) {

            throw new IllegalArgumentException(
                    "No se puede evaluar la política MFA "
                    + "de un usuario no válido");
        }

        if (usuario.getRol() == RolUsuario.ADMIN) {
            return true;
        }

        return usuario.isTercerFactorCorreoHabilitado();
    }
}
