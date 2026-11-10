
package esibuy.identidad.dto;

/**
 * Solicitud para preparar la vinculación de un
 * autenticador TOTP.
 */
public record PreparacionVinculacionTotpDTO(
        String tokenProceso
) {
}

