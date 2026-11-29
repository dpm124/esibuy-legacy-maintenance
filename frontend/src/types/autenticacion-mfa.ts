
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
 * Proceso temporal de autenticación cuando se requieren factores adicionales.
 */
export interface ProcesoAutenticacionMfa {
  tokenProceso: string;
  estado: EstadoAutenticacionMfa;
  fechaExpiracion: string;
}

/**
 * Respuesta del backend al iniciar sesión en /api/autenticacion-mfa/iniciar.
 *
 * Si el usuario tiene los factores desactivados, devuelve directamente la sesión
 * autenticada (tokenAcceso, rol, etc.).
 * Si tiene factores activos, devuelve el proceso temporal (tokenProceso, estado).
 */
export interface RespuestaInicioMfa {
  tokenProceso?: string;
  estado?: EstadoAutenticacionMfa;
  fechaExpiracion?: string;
  tokenAcceso?: string;
  rol?: string;
  email?: string;
  nombre?: string;
  imagen?: string | null;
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

export type TipoLimiteEnvioCodigo =
  | 'POR_HORA'
  | 'POR_DIA'
  | 'AMBOS';
