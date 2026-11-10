package esibuy.identidad.dto;

/**
 * Expresiones regulares compartidas por los DTO de gestión de usuarios y de
 * perfil.
 */
public final class PatronesValidacion {

    public static final String EMAIL = "^[a-zA-Z0-9_+&*-]+(?:\\.[a-zA-Z0-9_+&*-]+)*@(?:[a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,7}$";
    public static final String TELEFONO = "^\\d{9}$";

    private PatronesValidacion() {
    }
}
