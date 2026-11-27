package esibuy.identidad.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Petición para conmutar un factor individual (2FA o 3FA).
 *
 * Exige @NotNull para rechazar peticiones vacías {} y
 * contraseña actual para confirmar la desactivación.
 */
public record ActualizarFactorDto(
        @NotNull(message = "El estado del factor es obligatorio")
        Boolean activo,
        String contrasenaActual
) {
    public ActualizarFactorDto(Boolean activo) {
        this(activo, null);
    }
}
