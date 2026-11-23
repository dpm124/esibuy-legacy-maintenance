package esibuy.identidad.dto;

/**
 * Petición para conmutar un factor individual (2FA o 3FA).
 */
public record ActualizarFactorDto(
        boolean activo
) {
}
