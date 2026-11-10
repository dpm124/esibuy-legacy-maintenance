
package esibuy.identidad.dto;

/**
 * Resultado de continuar la autenticación tras
 * verificar el segundo factor.
 *
 * Ninguno de estos resultados constituye
 * una sesión autenticada.
 */
public enum ResultadoContinuacionMfa {

    TERCER_FACTOR_REQUERIDO,

    LISTO_PARA_FINALIZAR
}
