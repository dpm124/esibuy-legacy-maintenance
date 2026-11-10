
package esibuy.identidad.dto;

/**
 * HU-06: solicitud de recuperación de contraseña.
 *
 * @param email correo electrónico asociado a la cuenta
 */
public record SolicitudRecuperacionDTO(
        String email
) {
}

