package esibuy.exception;

import java.time.Instant;

import esibuy.identidad.dto.TipoLimiteEnvioCodigo;

/**
 * Respuesta de error con la fecha disponible y el tipo de límite alcanzado.
 */
public record RespuestaErrorLimite(
        int estado,
        String mensaje,
        Instant disponibleDesde,
        TipoLimiteEnvioCodigo tipoLimite) {
}
