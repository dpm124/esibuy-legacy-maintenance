package esibuy.tienda.dto;

import java.time.Instant;

public record ValoracionRespuestaDto(String productoId, int puntuacion, Instant fecha) {
}
