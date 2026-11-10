
package esibuy.identidad.dto;

/**
 * Solicitud para continuar un proceso MFA después
 * de verificar el segundo factor.
 */
public record ContinuacionMfaSolicitudDTO(
        String tokenProceso
) {
}
