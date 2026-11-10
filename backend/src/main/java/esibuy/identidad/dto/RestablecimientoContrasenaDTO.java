
package esibuy.identidad.dto;

/**
 * HU-06: restablecimiento de contraseña.
 *
 * @param token token temporal recibido por correo
 * @param nuevaContrasena nueva contraseña del usuario
 */
public record RestablecimientoContrasenaDTO(
        String token,
        String nuevaContrasena
) {
}
