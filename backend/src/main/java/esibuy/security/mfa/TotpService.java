
package esibuy.security.mfa;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.OptionalLong;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.stereotype.Service;

/**
 * Genera secretos Base32 y valida códigos TOTP según RFC 6238.
 *
 * La prevención de reutilización, el control de intentos
 * y la activación del autenticador se gestionarán desde
 * los servicios de persistencia.
 */
@Service
public class TotpService {

    private static final String ALFABETO_BASE32 =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private static final String ALGORITMO = "HmacSHA1";

    private static final int BYTES_SECRETO = 20;
    private static final int SEGUNDOS_POR_PERIODO = 30;
    private static final int MODULO_CODIGO = 1_000_000;

    private final SecureRandom generador = new SecureRandom();

    /**
     * Genera un secreto aleatorio de 160 bits, codificado
     * en Base32 sin relleno.
     *
     * @return secreto compatible con aplicaciones TOTP
     */
    public String generarSecreto() {
        byte[] bytes = new byte[BYTES_SECRETO];
        generador.nextBytes(bytes);
        return codificarBase32(bytes);
    }

    /**
     * Comprueba un código TOTP y devuelve el periodo
     * temporal al que corresponde.
     *
     * Se acepta el periodo actual y uno anterior o
     * posterior para compensar pequeños desfases de reloj.
     *
     * El periodo devuelto deberá consumirse atómicamente
     * para impedir reutilizar códigos.
     *
     * @return periodo válido o vacío si el código no coincide
     */
    public OptionalLong buscarPeriodoValido(
            String secretoBase32,
            String codigo,
            Instant ahora) {

        if (ahora == null || ahora.isBefore(Instant.EPOCH)) {
            throw new IllegalArgumentException(
                    "El instante de verificación no es válido");
        }

        if (!formatoCodigoValido(codigo)) {
            return OptionalLong.empty();
        }

        byte[] secreto = decodificarBase32(secretoBase32);

        long periodoActual =
                ahora.getEpochSecond() / SEGUNDOS_POR_PERIODO;

        for (int desplazamiento = 1;
                desplazamiento >= -1;
                desplazamiento--) {

            long periodo = periodoActual + desplazamiento;

            if (periodo >= 0 && compararCodigo(
                    codigo, generarCodigo(secreto, periodo))) {
                return OptionalLong.of(periodo);
            }
        }

        return OptionalLong.empty();
    }

    /**
     * Comprueba que el código contenga exactamente
     * seis dígitos ASCII.
     */
    private static boolean formatoCodigoValido(String codigo) {
        if (codigo == null || codigo.length() != 6) {
            return false;
        }

        for (int i = 0; i < codigo.length(); i++) {
            char caracter = codigo.charAt(i);
            if (caracter < '0' || caracter > '9') {
                return false;
            }
        }

        return true;
    }

    /**
     * Qué: Compara un código recibido con el esperado.
     * Para qué: Verificar la coincidencia del código TOTP.
     * Cómo: Convierte ambos a bytes ASCII y usa MessageDigest.isEqual.
     */
    private static boolean compararCodigo(
            String recibido, String esperado) {

        return MessageDigest.isEqual(
                recibido.getBytes(StandardCharsets.US_ASCII),
                esperado.getBytes(StandardCharsets.US_ASCII));
    }

    /**
     * Calcula el código HOTP correspondiente a un periodo.
     */
    private static String generarCodigo(
            byte[] secreto, long periodo) {

        try {
            Mac mac = Mac.getInstance(ALGORITMO);

            mac.init(new SecretKeySpec(secreto, ALGORITMO));

            byte[] firma = mac.doFinal(
                    ByteBuffer.allocate(Long.BYTES)
                            .putLong(periodo)
                            .array());

            int posicion = firma[firma.length - 1] & 0x0f;

            int truncado =
                    ((firma[posicion] & 0x7f) << 24)
                    | ((firma[posicion + 1] & 0xff) << 16)
                    | ((firma[posicion + 2] & 0xff) << 8)
                    | (firma[posicion + 3] & 0xff);

            return String.format(
                    Locale.ROOT,
                    "%06d",
                    truncado % MODULO_CODIGO);

        } catch (GeneralSecurityException excepcion) {
            throw new IllegalStateException(
                    "No se pudo calcular el código TOTP",
                    excepcion);
        }
    }

    /**
     * Codifica bytes mediante Base32 sin relleno.
     */
    private static String codificarBase32(byte[] datos) {
        StringBuilder resultado = new StringBuilder(32);

        int acumulador = 0;
        int bits = 0;

        for (byte dato : datos) {
            acumulador = (acumulador << 8) | (dato & 0xff);
            bits += 8;

            while (bits >= 5) {
                bits -= 5;
                resultado.append(ALFABETO_BASE32.charAt(
                        (acumulador >>> bits) & 31));
            }
        }

        if (bits > 0) {
            resultado.append(ALFABETO_BASE32.charAt(
                    (acumulador << (5 - bits)) & 31));
        }

        return resultado.toString();
    }

    /**
     * Decodifica los secretos Base32 de 160 bits
     * generados por ESIBuy.
     */
    private static byte[] decodificarBase32(String secreto) {
        if (secreto == null || secreto.length() != 32) {
            throw new IllegalArgumentException(
                    "El secreto TOTP debe contener "
                    + "32 caracteres Base32");
        }

        byte[] resultado = new byte[BYTES_SECRETO];

        int acumulador = 0;
        int bits = 0;
        int posicion = 0;

        for (int i = 0; i < secreto.length(); i++) {
            int valor = ALFABETO_BASE32.indexOf(
                    secreto.charAt(i));

            if (valor < 0) {
                throw new IllegalArgumentException(
                        "Secreto TOTP con formato Base32 inválido");
            }

            acumulador = (acumulador << 5) | valor;
            bits += 5;

            if (bits >= 8) {
                bits -= 8;
                resultado[posicion++] =
                        (byte) ((acumulador >>> bits) & 0xff);
            }
        }

        return resultado;
    }
}
