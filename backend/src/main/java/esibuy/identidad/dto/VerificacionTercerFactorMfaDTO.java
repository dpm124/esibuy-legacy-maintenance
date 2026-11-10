
package esibuy.identidad.dto;

/**
 * Solicitud de verificación del tercer factor
 * mediante un código OTP enviado por correo.
 *
 * @param tokenProceso token temporal MFA
 * @param codigo código de verificación recibido
 */
public record VerificacionTercerFactorMfaDTO(
        String tokenProceso,
        String codigo
) {
}

