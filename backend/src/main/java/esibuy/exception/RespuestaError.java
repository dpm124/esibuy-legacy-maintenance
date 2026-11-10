package esibuy.exception;

/**
 * Formato común de los errores que devuelve la API al frontend.
 */
public record RespuestaError(int estado, String mensaje) {
}
