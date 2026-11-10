package esibuy.identidad.dto;

import java.time.Instant;

public record UsuarioResumenDto(
        String id,
        String nombre,
        String apellidos,
        String email,
        String rol,
        String estado,
        Instant fechaRegistro) {
}
