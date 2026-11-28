
package esibuy.identidad.service;

import org.springframework.stereotype.Service;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;

/**
 * Define cuándo debe exigirse el tercer factor de
 * autenticación mediante un código por correo.
 *
 * Los administradores y creadores (vendedores) siempre deben completarlo (RQ-16).
 * Los demás usuarios (clientes) pueden habilitarlo voluntariamente.
 */
@Service
public class PoliticaTercerFactorService {

    /**
     * Qué: Determina si un usuario debe verificar un OTP por correo.
     * Para qué: Aplicar la política del tercer factor durante el inicio de sesión (RQ-16).
     * Cómo: Exige un usuario activo con rol, obliga a administradores y creadores (vendedores),
     * y consulta la opción habilitada para los clientes.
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

        if (usuario.getRol() == RolUsuario.ADMIN || usuario.getRol() == RolUsuario.VENDEDOR) {
            return true;
        }

        return usuario.isTercerFactorCorreoHabilitado();
    }
}
