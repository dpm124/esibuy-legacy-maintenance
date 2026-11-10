
package esibuy.identidad.dto;

import java.time.Instant;

/**
 * Datos necesarios para mostrar la configuración inicial TOTP.
 *
 * La URI contiene el secreto compartido y debe tratarse
 * como información confidencial.
 */
public record VinculacionTotpPreparada(
        String uriConfiguracion,
        Instant fechaExpiracion
) {
}
