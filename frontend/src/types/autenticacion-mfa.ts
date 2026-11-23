
/**
 * Estados de un proceso temporal de autenticación MFA.
 *
 * Ninguno de estos estados concede acceso por sí mismo.
 */
export type EstadoAutenticacionMfa =
  | 'CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE'
  | 'CONFIGURACION_TOTP_PENDIENTE'
  | 'ACTIVACION_TOTP_EN_CURSO'
  | 'SEGUNDO_FACTOR_PENDIENTE'
  | 'SEGUNDO_FACTOR_VERIFICADO'
  | 'TERCER_FACTOR_PENDIENTE'
  | 'TERCER_FACTOR_VERIFICADO'
  | 'CONSUMIDA';

/**
 * Respuesta del primer factor de autenticación.
 *
 * tokenProceso no es un token de sesión.
 */
export interface ProcesoAutenticacionMfa {
  tokenProceso: string;
  estado: EstadoAutenticacionMfa;
  fechaExpiracion: string;
}

/**
 * Datos de configuración para Google Authenticator.
 *
 * La URI contiene un secreto y debe permanecer
 * exclusivamente en memoria durante la vinculación.
 */
export interface VinculacionTotpPreparada {
  uriConfiguracion: string;
  fechaExpiracion: string;
}

/**
 * Decisión del backend después de verificar TOTP.
 */
export type ResultadoContinuacionMfa =
  | 'TERCER_FACTOR_REQUERIDO'
  | 'LISTO_PARA_FINALIZAR';

export interface ContinuacionMfaRespuesta {
  resultado: ResultadoContinuacionMfa;
}

/**
 * Códigos de respaldo de un solo uso entregados tras configurar 2FA.
 */
export interface CodigosRespaldoMfa {
  backupCodes: string[];
  mensaje: string;
}
