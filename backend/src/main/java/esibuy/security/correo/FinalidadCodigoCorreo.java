package esibuy.security.correo;

/**
 * Identifica la finalidad de un código OTP enviado por correo.
 *
 * Impide utilizar un código generado para una operación
 * de seguridad diferente.
 */
public enum FinalidadCodigoCorreo {

    VINCULACION_TOTP,

    TERCER_FACTOR
}
