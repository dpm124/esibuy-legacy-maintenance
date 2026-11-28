package esibuy.identidad.dto;

/**
 * Estado de configuración de los factores de autenticación (2FA y 3FA) para un cliente.
 */
public record ConfiguracionSeguridadDto(
        boolean segundoFactorHabilitado,
        boolean tercerFactorHabilitado,
        boolean totpConfigurado
) {
    public ConfiguracionSeguridadDto(boolean segundoFactorHabilitado, boolean tercerFactorHabilitado) {
        this(segundoFactorHabilitado, tercerFactorHabilitado, false);
    }
}
