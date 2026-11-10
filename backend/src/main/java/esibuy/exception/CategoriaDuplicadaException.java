package esibuy.exception;

public class CategoriaDuplicadaException extends ConflictoException {

    public CategoriaDuplicadaException(String nombre) {
        super("Ya existe una categoría con el nombre «" + nombre + "»");
    }
}
