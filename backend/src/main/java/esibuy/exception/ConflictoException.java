package esibuy.exception;

/**
 * Operación que choca con el estado actual de los datos (nombre repetido, recurso en uso...).
 * La API la devuelve como 409 Conflict con el mensaje de la excepción.
 */
public abstract class ConflictoException extends RuntimeException {

    protected ConflictoException(String mensaje) {
        super(mensaje);
    }
}
