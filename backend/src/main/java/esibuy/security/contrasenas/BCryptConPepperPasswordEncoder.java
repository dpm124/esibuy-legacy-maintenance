package esibuy.security.contrasenas;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** BCrypt de coste 12 con prehash HMAC-SHA-256 y compatibilidad con hashes heredados. */
public final class BCryptConPepperPasswordEncoder implements PasswordEncoder {

    private static final String PREFIJO = "{bcrypt12-pepper-v1}";
    private static final String ALGORITMO_HMAC = "HmacSHA256";
    private static final String PEPPER_REQUERIDO =
            "Configura ESIBUY_PASSWORD_PEPPER con un secreto externo de al menos 32 bytes.";

    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder(12);
    private final byte[] pepper;

    public BCryptConPepperPasswordEncoder(String pepper) {
        this.pepper = pepper == null ? new byte[0] : pepper.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String encode(CharSequence rawPassword) {
        exigirPepper();
        return PREFIJO + bcrypt.encode(prehash(rawPassword));
    }

    @Override
    public boolean matches(CharSequence rawPassword, String encodedPassword) {
        if (encodedPassword == null) {
            return false;
        }

        if (encodedPassword.startsWith(PREFIJO)) {
            exigirPepper();
            return bcrypt.matches(
                    prehash(rawPassword),
                    encodedPassword.substring(PREFIJO.length())
            );
        }

        // Los hashes guardados antes de introducir el pepper siguen siendo válidos.
        return bcrypt.matches(rawPassword, encodedPassword);
    }

    @Override
    public boolean upgradeEncoding(String encodedPassword) {
        if (encodedPassword == null || !encodedPassword.startsWith(PREFIJO)) {
            return true;
        }
        return bcrypt.upgradeEncoding(encodedPassword.substring(PREFIJO.length()));
    }

    private String prehash(CharSequence rawPassword) {
        if (rawPassword == null) {
            throw new IllegalArgumentException("La contraseña es obligatoria.");
        }

        try {
            Mac mac = Mac.getInstance(ALGORITMO_HMAC);
            mac.init(new SecretKeySpec(pepper, ALGORITMO_HMAC));
            byte[] resultado = mac.doFinal(rawPassword.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resultado);
        } catch (GeneralSecurityException excepcion) {
            throw new IllegalStateException("No se pudo preparar la contraseña para BCrypt.", excepcion);
        }
    }

    private void exigirPepper() {
        if (pepper.length < 32) {
            throw new IllegalStateException(PEPPER_REQUERIDO);
        }
    }
}
