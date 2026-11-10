package esibuy.tienda.dto;

import java.time.Instant;

public record CategoriaRespuesta(
        String id,
        String nombre,
        String descripcion,
        Instant fechaCreacion,
        Instant fechaModificacion) {
}
