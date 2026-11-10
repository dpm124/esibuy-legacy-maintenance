package esibuy.security.cifrado;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Cifra y descifra datos sensibles antes de guardarlos en MongoDB (por ejemplo, el IBAN y el titular de las
 * cuentas bancarias). Así, quien vea la base de datos (Compass, una copia de seguridad…) no puede leerlos.
 *
 * Cómo funciona:
 *  - Usa AES-256 en modo GCM, el cifrado que recomiendan hoy los estándares: además de ocultar el dato,
 *    detecta si alguien lo ha modificado.
 *  - Cada vez que se cifra se usa un "vector de inicialización" (IV) aleatorio de 12 bytes. Por eso el mismo
 *    IBAN cifrado dos veces da textos distintos y no se puede saber si dos clientes tienen el mismo.
 *  - Lo que se guarda es {@code "cif:v1:"} + Base64(IV + texto cifrado). El prefijo sirve para reconocer un
 *    dato cifrado (los datos guardados antes de cifrar se siguen pudiendo leer) y la "v1" para poder cambiar
 *    de método en el futuro sin romper los datos antiguos.
 *
 * La clave (32 bytes en Base64) sale de la propiedad {@code esibuy.cifrado.clave} de application.properties,
 * que a su vez la lee de la variable de entorno ESIBUY_CLAVE_CIFRADO. La que viene escrita allí es solo para
 * desarrollo: en un servidor real se pone otra en la variable de entorno y nunca se sube al repositorio.
 *
 * {@code @Component}: Spring crea un único objeto de esta clase y se lo pasa a quien lo necesite (MetodoPagoService).
 */
@Component
public class CifradoDatos {

    /** Marca que llevan delante los datos cifrados con esta versión. */
    static final String PREFIJO = "cif:v1:";

    private static final Logger LOG = LoggerFactory.getLogger(CifradoDatos.class);
    private static final String ALGORITMO = "AES";
    private static final String TRANSFORMACION = "AES/GCM/NoPadding";
    /** AES-256: la clave tiene que medir 32 bytes. */
    private static final int BYTES_CLAVE = 32;
    /** Tamaño recomendado del IV en GCM. */
    private static final int BYTES_IV = 12;
    /** Tamaño de la etiqueta que comprueba que nadie ha tocado el dato. */
    private static final int BITS_ETIQUETA = 128;
    /** Generador de números aleatorios seguro (para los IV). */
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final SecretKey clave;

    /**
     * Spring llama a este constructor con la clave de application.properties.
     *
     * @param claveBase64 clave de 32 bytes escrita en Base64
     * @throws IllegalStateException si la clave no es Base64 o no mide 32 bytes (la aplicación no arranca:
     *                               mejor eso que guardar datos mal cifrados)
     */
    public CifradoDatos(@Value("${esibuy.cifrado.clave}") String claveBase64) {
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(claveBase64.trim());
        } catch (IllegalArgumentException excepcion) {
            throw new IllegalStateException("esibuy.cifrado.clave no está en Base64", excepcion);
        }
        if (bytes.length != BYTES_CLAVE) {
            throw new IllegalStateException("esibuy.cifrado.clave tiene que medir 32 bytes (AES-256)");
        }
        this.clave = new SecretKeySpec(bytes, ALGORITMO);
    }

    /**
     * Cifra un texto para guardarlo en la base de datos.
     *
     * @param texto dato en claro (puede ser null)
     * @return "cif:v1:..." con el dato cifrado, o null si el texto es null
     * @throws IllegalStateException si Java no puede cifrar (no debería pasar: AES-GCM viene con todas las JVM)
     */
    public String cifrar(String texto) {
        if (texto == null) {
            return null;
        }
        try {
            byte[] iv = new byte[BYTES_IV];
            ALEATORIO.nextBytes(iv);
            Cipher cifrador = Cipher.getInstance(TRANSFORMACION);
            cifrador.init(Cipher.ENCRYPT_MODE, clave, new GCMParameterSpec(BITS_ETIQUETA, iv));
            byte[] cifrado = cifrador.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            // Se guardan juntos el IV y el texto cifrado: para descifrar hacen falta los dos
            byte[] juntos = ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array();
            return PREFIJO + Base64.getEncoder().encodeToString(juntos);
        } catch (GeneralSecurityException excepcion) {
            throw new IllegalStateException("No se ha podido cifrar el dato", excepcion);
        }
    }

    /**
     * Descifra un dato guardado con {@link #cifrar(String)}.
     *
     * @param guardado lo que hay en la base de datos (puede ser null)
     * @return el dato en claro; el mismo texto si no estaba cifrado (datos guardados antes de cifrar);
     *         o null si es null o no se puede descifrar (por ejemplo, porque se cifró con otra clave)
     */
    public String descifrar(String guardado) {
        if (guardado == null || !guardado.startsWith(PREFIJO)) {
            return guardado;
        }
        try {
            byte[] juntos = Base64.getDecoder().decode(guardado.substring(PREFIJO.length()));
            Cipher descifrador = Cipher.getInstance(TRANSFORMACION);
            descifrador.init(Cipher.DECRYPT_MODE, clave, new GCMParameterSpec(BITS_ETIQUETA, juntos, 0, BYTES_IV));
            byte[] claro = descifrador.doFinal(juntos, BYTES_IV, juntos.length - BYTES_IV);
            return new String(claro, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException excepcion) {
            // Clave distinta o dato estropeado: se avisa en la consola y la pantalla enseña el método sin ese dato
            LOG.warn("No se ha podido descifrar un dato guardado: {}", excepcion.getMessage());
            return null;
        }
    }
}
