
package esibuy.identidad.dto;

/**
 * Credenciales proporcionadas para iniciar
 * un proceso de autenticación multifactor.
 *
 * No representa una sesión autenticada.
 */
public record InicioMfaSolicitudDTO(
        String correo,
        String contrasena
) {
}

