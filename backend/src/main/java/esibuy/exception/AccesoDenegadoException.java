package esibuy.exception;

public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException() {
        super("El usuario no tiene permisos para realizar esta operación");
    }

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}