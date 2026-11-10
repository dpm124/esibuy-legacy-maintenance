package esibuy.security.contrasenas;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PoliticaContrasena {

    private static final int LONGITUD_MINIMA = 8;
    private static final int LONGITUD_MINIMA_IDENTIFICADOR = 4;

    private static final Set<String> CONTRASENAS_COMUNES = Set.of(
        "password1!",
        "password123!",
        "password@123",
        "admin123!",
        "admin@123",
        "qwerty123!",
        "qwerty1!",
        "welcome123!",
        "welcome1!"
        );

    //Un unico método público para validar la contraseña y los datos personales
    public void validar(String contrasena, String correo, String nombreUsuario) {
        validar(contrasena);
        validarDatosPersonales(contrasena, correo, nombreUsuario);
    }

    // Validar los requisitos de complejidad
    public void validar(String contrasena) {

        if (contrasena == null ||
                contrasena.codePointCount(0, contrasena.length()) < LONGITUD_MINIMA) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La contraseña debe tener al menos 8 caracteres."
            );
        }

        boolean tieneMayuscula = contrasena.codePoints()
                .anyMatch(Character::isUpperCase);

        boolean tieneMinuscula = contrasena.codePoints()
                .anyMatch(Character::isLowerCase);

        boolean tieneNumero = contrasena.codePoints()
                .anyMatch(Character::isDigit);

        boolean tieneEspecial = contrasena.codePoints()
                .anyMatch(c -> !Character.isLetterOrDigit(c)
                        && !Character.isWhitespace(c)
                        && !Character.isISOControl(c));

        if (!tieneMayuscula || !tieneMinuscula ||
                !tieneNumero || !tieneEspecial) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La contraseña debe contener al menos una mayúscula, "
                    + "una minúscula, un número y un carácter especial."
            );
        }

        if (CONTRASENAS_COMUNES.contains(
                contrasena.toLowerCase(Locale.ROOT))) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La contraseña es demasiado común. Elige una más segura."
                );
        }
    }

    // Validar que la contraseña no contenga datos personales
    public void validarDatosPersonales(
            String contrasena,
            String correo,
            String nombreUsuario) {

        if (contrasena == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La contraseña no puede ser nula."
            );
        }

        String claveNormalizada = normalizar(contrasena);

        if (correo != null && !correo.isBlank()) {

            String email = correo.toLowerCase(Locale.ROOT);

            // Comprobar el correo electrónico completo
            if (contrasena.toLowerCase(Locale.ROOT).contains(email)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La contraseña no puede contener el correo electrónico."
                );
            }

            // Extraer y normalizar el identificador
            String identificador = email.split("@", 2)[0];
            String identificadorNormalizado = normalizar(identificador);

            if (identificadorNormalizado.length() >= LONGITUD_MINIMA_IDENTIFICADOR
                    && claveNormalizada.contains(identificadorNormalizado)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La contraseña no puede contener el identificador del correo."
                );
            }
        }

        if (nombreUsuario != null && !nombreUsuario.isBlank()) {

            String usuarioNormalizado = normalizar(nombreUsuario);

            if (usuarioNormalizado.length() >= LONGITUD_MINIMA_IDENTIFICADOR
                    && claveNormalizada.contains(usuarioNormalizado)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "La contraseña no puede contener el nombre del usuario."
                );
            }
        }
    }

    // Normalización utilizada exclusivamente para comparar datos personales
    private String normalizar(String texto) {

        String resultado = texto.toLowerCase(Locale.ROOT);

        resultado = Normalizer.normalize(
                resultado, Normalizer.Form.NFD
        );

        resultado = resultado.replaceAll("\\p{M}+", "");

        resultado = resultado.replaceAll("[._-]", "");

        return resultado;
    }
}
