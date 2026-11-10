package esibuy.identidad.model;

/**
 * Estados posibles de un proceso de autenticación multifactor.
 *
 * Ninguno de estos estados concede permisos de acceso a ESIBuy.
 * La sesión definitiva solo se crea al completar todos los
 * factores exigidos.
 */
public enum EstadoAutenticacion {

    CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE,

    CONFIGURACION_TOTP_PENDIENTE,

    ACTIVACION_TOTP_EN_CURSO,

    SEGUNDO_FACTOR_PENDIENTE,

    SEGUNDO_FACTOR_VERIFICADO,

    TERCER_FACTOR_PENDIENTE,

    CONSUMIDA,
    
    TERCER_FACTOR_VERIFICADO
}