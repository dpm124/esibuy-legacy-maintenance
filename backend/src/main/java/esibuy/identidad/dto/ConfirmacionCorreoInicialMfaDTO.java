
package esibuy.identidad.dto;

/**
 * Solicitud de confirmación inicial del correo.
 */
public record ConfirmacionCorreoInicialMfaDTO(
        String tokenProceso,
        String codigo
) {
}
