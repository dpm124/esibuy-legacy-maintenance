
package esibuy.identidad.dto;

/**
 * Solicitud de verificación TOTP durante el inicio
 * de sesión multifactor.
 *
 * El token identifica un proceso temporal, no una
 * sesión autenticada.
 *
 * @param tokenProceso token temporal MFA
 * @param codigo código generado por el autenticador
 */
public record VerificacionSegundoFactorMfaDTO(
        String tokenProceso,
        String codigo
) {
}

