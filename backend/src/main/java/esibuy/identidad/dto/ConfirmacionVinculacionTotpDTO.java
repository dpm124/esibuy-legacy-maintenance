
package esibuy.identidad.dto;

/**
 * Solicitud para confirmar la vinculación TOTP.
 *
 * El código corresponde al generado por la
 * aplicación autenticadora del usuario.
 */
public record ConfirmacionVinculacionTotpDTO(
        String tokenProceso,
        String codigo
) {
}

