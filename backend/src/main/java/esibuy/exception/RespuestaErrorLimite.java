package esibuy.exception;

import java.time.Instant;

/**
 * Respuesta de error que incluye cuándo se podrá repetir la solicitud.
 */
public record RespuestaErrorLimite(
        int estado,
        String mensaje,
        Instant disponibleDesde) {
}
