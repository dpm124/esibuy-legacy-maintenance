
package esibuy.security.mfa;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Protege los secretos TOTP mediante AES-256-GCM.
 *
 * La clave se obtiene de la configuración externa y nunca
 * debe almacenarse en MongoDB ni incluirse en Git.
 *
 * El identificador del usuario se utiliza como dato
 * autenticado adicional para vincular el secreto a su cuenta.
 */
@Service
public class CifradoTotpService {

    private static final String ALGORITMO = "AES/GCM/NoPadding";
    private static final int BYTES_CLAVE = 32;
    private static final int BYTES_VECTOR = 12;
    private static final int BITS_ETIQUETA = 128;

    private final SecretKey clave;
    private final SecureRandom generadorAleatorio = new SecureRandom();

    /**
     * Recibe la clave AES codificada en Base64.
     *
     * Durante la construcción incremental de HU-02 se permite
     * iniciar la aplicación sin clave, pero ninguna operación
     * de cifrado o descifrado podrá ejecutarse sin ella.
     */
    public CifradoTotpService(
            @Value("${ESIBUY_TOTP_AES_KEY:}") String claveBase64) {
        this.clave = prepararClave(claveBase64);
    }

    /**
     * Cifra un secreto TOTP para un usuario determinado.
     *
     * Cada operación utiliza un vector aleatorio nuevo.
     *
     * @param usuarioId identificador del propietario
     * @param secretoBase32 secreto TOTP sin cifrar
     * @return secreto cifrado y vector de inicialización
     */
    public SecretoTotpCifrado cifrar(
            String usuarioId,
            String secretoBase32) {

        validarTexto(usuarioId);
        validarTexto(secretoBase32);

        byte[] vector = new byte[BYTES_VECTOR];
        generadorAleatorio.nextBytes(vector);

        try {
            Cipher cifrador = configurarCifrador(
                    Cipher.ENCRYPT_MODE, usuarioId, vector);

            byte[] contenidoCifrado = cifrador.doFinal(
                    secretoBase32.getBytes(StandardCharsets.UTF_8));

            return new SecretoTotpCifrado(
                    Base64.getEncoder().encodeToString(contenidoCifrado),
                    Base64.getEncoder().encodeToString(vector)
            );

        } catch (GeneralSecurityException excepcion) {
            throw new IllegalStateException(
                    "No se pudo cifrar el secreto TOTP", excepcion);
        }
    }

    /**
     * Recupera un secreto previamente cifrado.
     *
     * El identificador debe corresponder al propietario
     * original del secreto.
     *
     * @param usuarioId identificador del propietario
     * @param secretoCifrado contenido cifrado en Base64
     * @param vectorInicializacion vector en Base64
     * @return secreto TOTP descifrado
     */
    public String descifrar(
            String usuarioId,
            String secretoCifrado,
            String vectorInicializacion) {

        validarTexto(usuarioId);
        validarTexto(secretoCifrado);
        validarTexto(vectorInicializacion);

        try {
            byte[] vector = Base64.getDecoder()
                    .decode(vectorInicializacion);

            if (vector.length != BYTES_VECTOR) {
                throw new IllegalArgumentException(
                        "Vector de inicialización inválido");
            }

            byte[] contenidoCifrado = Base64.getDecoder()
                    .decode(secretoCifrado);

            Cipher cifrador = configurarCifrador(
                    Cipher.DECRYPT_MODE, usuarioId, vector);

            byte[] contenidoOriginal =
                    cifrador.doFinal(contenidoCifrado);

            return new String(
                    contenidoOriginal, StandardCharsets.UTF_8);

        } catch (GeneralSecurityException
                | IllegalArgumentException excepcion) {

            throw new IllegalStateException(
                    "No se pudo descifrar el secreto TOTP", excepcion);
        }
    }

    /**
     * Configura AES-GCM y vincula criptográficamente
     * el secreto con el identificador del usuario.
     */
    private Cipher configurarCifrador(
            int modo,
            String usuarioId,
            byte[] vector) throws GeneralSecurityException {

        if (clave == null) {
            throw new IllegalStateException(
                    "La clave de cifrado TOTP no está configurada");
        }

        Cipher cifrador = Cipher.getInstance(ALGORITMO);

        cifrador.init(
                modo,
                clave,
                new GCMParameterSpec(BITS_ETIQUETA, vector)
        );

        cifrador.updateAAD(
                usuarioId.getBytes(StandardCharsets.UTF_8));

        return cifrador;
    }

    /**
     * Decodifica y valida la clave AES-256.
     */
    private static SecretKey prepararClave(String claveBase64) {

        if (claveBase64 == null || claveBase64.isBlank()) {
            return null;
        }

        try {
            byte[] bytes = Base64.getDecoder().decode(claveBase64);

            if (bytes.length != BYTES_CLAVE) {
                throw new IllegalStateException(
                        "La clave TOTP debe tener 32 bytes");
            }

            return new SecretKeySpec(bytes, "AES");

        } catch (IllegalArgumentException excepcion) {
            throw new IllegalStateException(
                    "La clave TOTP no tiene un formato Base64 válido",
                    excepcion);
        }
    }

    /**
     * Qué: Comprueba un texto necesario para el cifrado.
     * Para qué: Evitar procesar valores ausentes.
     * Cómo: Rechaza cadenas nulas o en blanco.
     */
    private static void validarTexto(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(
                    "El valor proporcionado es obligatorio");
        }
    }
}
