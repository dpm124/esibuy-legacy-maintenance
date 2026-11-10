
package esibuy.identidad.dto;

/**
 * Solicitud de envío del código de confirmación
 * inicial del correo durante la configuración MFA.
 */
public record SolicitudCorreoInicialMfaDTO(
        String tokenProceso
) {
}
