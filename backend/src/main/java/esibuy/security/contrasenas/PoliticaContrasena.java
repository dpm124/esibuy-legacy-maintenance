package esibuy.security.contrasenas;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class PoliticaContrasena {

    private static final int LONGITUD_MINIMA = 8;
    private static final int LONGITUD_MINIMA_IDENTIFICADOR = 4;

    private static final Set<String> CONTRASENAS_COMUNES = Set.of(
        "123456",
        "12345678",
        "123456789",
        "1234567890",
        "12345678910",
        "1234567",
        "12345",
        "123123",
        "123321",
        "111111",
        "000000",
        "112233",
        "654321",
        "987654321",
        "password",
        "password1",
        "password1!",
        "password12",
        "password123",
        "password123!",
        "password@123",
        "p@ssw0rd",
        "p@ssword",
        "passw0rd",
        "iloveyou",
        "iloveyou1",
        "sunshine",
        "sunshine1",
        "princess",
        "football",
        "football1",
        "baseball",
        "dragon",
        "monkey",
        "shadow",
        "master",
        "letmein",
        "welcome",
        "welcome1",
        "welcome123",
        "qwerty",
        "qwerty1",
        "qwerty123",
        "qwerty123!",
        "qwertyuiop",
        "asdfghjkl",
        "zxcvbnm",
        "abc123",
        "admin",
        "admin123",
        "admin123!",
        "admin@123",
        "administrator",
        "root1234",
        "changeme",
        "changeme1",
        "secret123",
        "secret123!",
        "login123",
        "pass1234",
        "test1234",
        "temp1234",
        "student",
        "student1",
        "trustno1",
        "whatever",
        "computer",
        "michael",
        "jessica",
        "charlie",
        "jordan23",
        "pokemon",
        "starwars",
        "qazwsx",
        "qazwsx123",
        "1q2w3e4r",
        "1qaz2wsx",
        "1q2w3e4r5t",
        "abcd1234",
        "password!",
        "password1234",
        "passw0rd!",
        "welcome1!",
        "welcome123!",
        "hello123",
        "hola1234",
        "holamundo",
        "esibuy123",
        "contraseña",
        "contrasena",
        "tequiero",
        "tequiero1",
        "barcelona",
        "madrid123",
        "sevilla123",
        "valencia123",
        "españa123",
        "espana123",
        "verano2024",
        "invierno2024",
        "enero2024",
        "abril2024",
        "qwerty2024",
        "password2024",
        "admin2024",
        "empresa123",
        "usuario123",
        "usuario1",
        "clave123",
        "clave1234",
        "miclave123",
        "123456aA!",
        "qwertyA1!",
        "welcomeA1!",
        "adminA1!",
        "passwordA1!"
        );

    private final ComprobadorContrasenaFiltrada verificadorContrasenaFiltrada;

    /** Constructor para usos aislados de la política; Spring inyecta el verificador real. */
    public PoliticaContrasena() {
        this(contrasena -> false);
    }

    @Autowired
    public PoliticaContrasena(ComprobadorContrasenaFiltrada verificadorContrasenaFiltrada) {
        this.verificadorContrasenaFiltrada = verificadorContrasenaFiltrada;
    }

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

        if (verificadorContrasenaFiltrada.estaFiltrada(contrasena)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La contraseña aparece en filtraciones conocidas. Elige una diferente."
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
