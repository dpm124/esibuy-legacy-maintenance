
package esibuy.identidad.dto;

/**
 * Indica el siguiente paso del proceso MFA.
 *
 * No contiene una sesión ni un token de acceso.
 */
public record ContinuacionMfaRespuestaDTO(
        ResultadoContinuacionMfa resultado
) {
}
