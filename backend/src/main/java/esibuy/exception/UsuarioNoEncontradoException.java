package esibuy.exception;

public class UsuarioNoEncontradoException extends RecursoNoEncontradoException {

    public UsuarioNoEncontradoException(String idUsuario) {
        super("No se ha encontrado el usuario " + idUsuario);
    }
}