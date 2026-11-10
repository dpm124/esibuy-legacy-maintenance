package esibuy.exception;

/**
 * El recurso pedido no existe (o ya se borró). La API la devuelve como 404 Not Found.
 */
public class RecursoNoEncontradoException extends RuntimeException {

    public RecursoNoEncontradoException(String mensaje) {
        super(mensaje);
    }
}
