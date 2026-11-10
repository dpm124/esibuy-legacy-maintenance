package esibuy.exception;

public class CategoriaEnUsoException extends ConflictoException {

    public CategoriaEnUsoException(String nombre) {
        super("No se puede borrar la categoría «" + nombre + "» porque la usan productos o vendedores");
    }
}
