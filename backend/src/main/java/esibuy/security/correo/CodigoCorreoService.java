
package esibuy.security.correo;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Genera y protege códigos OTP de correo electrónico.
 *
 * Los verificadores se calculan mediante HMAC-SHA256,
 * asociados al proceso temporal y a su finalidad.
 *
 * No gestiona envíos, caducidades, intentos ni consumo.
 * Estas responsabilidades corresponden a los servicios
 * de autenticación y persistencia.
 */
@Service
public class CodigoCorreoService {

    private static final String ALGORITMO = "HmacSHA256";
    private static final int BYTES_CLAVE = 32;
    private static final int CANTIDAD_CODIGOS = 1_000_000;
    private static final String PREFIJO = "ESIBUY|OTP_CORREO|V1|";

    private final SecureRandom generadorAleatorio = new SecureRandom();
    private final SecretKeySpec clave;

    /**
     * Recibe la clave HMAC codificada en Base64.
     *
     * Durante el desarrollo puede no estar configurada,
     * pero ninguna operación criptográfica funcionará
     * sin una clave válida.
     */
    public CodigoCorreoService(
            @Value("${ESIBUY_OTP_HMAC_KEY:}") String claveBase64) {

        if (claveBase64 == null || claveBase64.isBlank()) {
            this.clave = null;
            return;
        }

        try {
            byte[] bytes = Base64.getDecoder().decode(claveBase64);

            if (bytes.length != BYTES_CLAVE) {
                throw new IllegalStateException(
                        "La clave HMAC debe contener 32 bytes");
            }

            this.clave = new SecretKeySpec(bytes, ALGORITMO);

        } catch (IllegalArgumentException excepcion) {
            throw new IllegalStateException(
                    "Formato Base64 de clave HMAC inválido",
                    excepcion);
        }
    }

    /**
     * Genera un código aleatorio de seis dígitos.
     *
     * Conserva los ceros iniciales.
     *
     * @return código OTP en claro para su envío
     */
    public String generarCodigo() {
        exigirClave();

        return String.format(
                Locale.ROOT,
                "%06d",
                generadorAleatorio.nextInt(CANTIDAD_CODIGOS));
    }

    /**
     * Genera el verificador protegido de un código.
     *
     * El código original no debe almacenarse en MongoDB.
     *
     * @param hashTokenProceso hash del proceso MFA
     * @param finalidad operación para la que sirve el código
     * @param codigo código OTP generado
     * @return verificador HMAC codificado en Base64
     */
    public String generarVerificador(
            String hashTokenProceso,
            FinalidadCodigoCorreo finalidad,
            String codigo) {

        validarContexto(hashTokenProceso, finalidad);

        if (!formatoCodigoValido(codigo)) {
            throw new IllegalArgumentException(
                    "El código debe contener seis dígitos");
        }

        return Base64.getEncoder().encodeToString(
                calcularHmac(hashTokenProceso, finalidad, codigo));
    }

    /**
     * Comprueba si un código coincide con el verificador
     * almacenado para un proceso y una finalidad.
     *
     * @return true si el código coincide
     */
    public boolean verificarCodigo(
            String hashTokenProceso,
            FinalidadCodigoCorreo finalidad,
            String codigo,
            String verificadorGuardado) {

        validarContexto(hashTokenProceso, finalidad);

        if (!formatoCodigoValido(codigo)
                || verificadorGuardado == null
                || verificadorGuardado.isBlank()) {
            return false;
        }

        try {
            byte[] esperado = Base64.getDecoder()
                    .decode(verificadorGuardado);

            byte[] calculado = calcularHmac(
                    hashTokenProceso, finalidad, codigo);

            return MessageDigest.isEqual(esperado, calculado);

        } catch (IllegalArgumentException excepcion) {
            return false;
        }
    }

    /**
     * Calcula HMAC-SHA256 utilizando una clave secreta.
     */
    private byte[] calcularHmac(
            String hashTokenProceso,
            FinalidadCodigoCorreo finalidad,
            String codigo) {

        exigirClave();

        String mensaje = PREFIJO
                + finalidad.name()
                + "|"
                + hashTokenProceso
                + "|"
                + codigo;

        try {
            Mac mac = Mac.getInstance(ALGORITMO);
            mac.init(clave);

            return mac.doFinal(
                    mensaje.getBytes(StandardCharsets.UTF_8));

        } catch (GeneralSecurityException excepcion) {
            throw new IllegalStateException(
                    "No se pudo calcular el HMAC del código",
                    excepcion);
        }
    }

    /**
     * Qué: Comprueba que se ha configurado la clave HMAC.
     * Para qué: Impedir operaciones con códigos sin la clave necesaria.
     * Cómo: Lanza una excepción si la clave es nula.
     */
    private void exigirClave() {
        if (clave == null) {
            throw new IllegalStateException(
                    "La clave HMAC de OTP no está configurada");
        }
    }

    /**
     * Qué: Valida el contexto de un código de correo.
     * Para qué: Vincular el código a un proceso y una finalidad válidos.
     * Cómo: Exige un hash hexadecimal de 64 caracteres y una finalidad no nula.
     */
    private static void validarContexto(
            String hashTokenProceso,
            FinalidadCodigoCorreo finalidad) {

        if (hashTokenProceso == null
                || !hashTokenProceso.matches("[0-9a-f]{64}")
                || finalidad == null) {
            throw new IllegalArgumentException(
                    "Contexto de verificación OTP inválido");
        }
    }

    /**
     * Qué: Comprueba el formato de un código de correo.
     * Para qué: Rechazar valores distintos del formato esperado.
     * Cómo: Exige seis dígitos y un valor no nulo.
     */
    private static boolean formatoCodigoValido(String codigo) {
        return codigo != null
            && codigo.matches("\\d{6}");
    }
}
