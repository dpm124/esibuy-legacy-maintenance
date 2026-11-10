
package esibuy.identidad.dto;

/**
 * Solicitud para finalizar un proceso MFA.
 *
 * El token temporal se consume cuando se concede
 * correctamente una sesión autenticada.
 *
 * @param tokenProceso token temporal del proceso MFA
 */
public record FinalizacionMfaSolicitudDTO(
        String tokenProceso
) {
}

