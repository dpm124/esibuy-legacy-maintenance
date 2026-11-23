package esibuy.identidad.dto;

/**
 * Petición para actualizar la configuración de factores de autenticación (2FA y 3FA).
 */
public record ActualizarSeguridadDto(
        Boolean segundoFactorHabilitado,
        Boolean tercerFactorHabilitado
) {
}
