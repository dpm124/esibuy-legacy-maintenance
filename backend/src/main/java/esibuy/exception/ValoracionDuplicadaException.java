package esibuy.exception;

/**
 * El cliente ya valoró ese producto (HU-19: una única valoración por cliente y producto).
 * La API la devuelve como 409 Conflict.
 */
public class ValoracionDuplicadaException extends ConflictoException {

    public ValoracionDuplicadaException() {
        super("Ya has valorado este producto");
    }
}
