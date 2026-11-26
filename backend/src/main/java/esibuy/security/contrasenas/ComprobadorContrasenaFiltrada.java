package esibuy.security.contrasenas;

@FunctionalInterface
public interface ComprobadorContrasenaFiltrada {

    boolean estaFiltrada(String contrasena);
}
