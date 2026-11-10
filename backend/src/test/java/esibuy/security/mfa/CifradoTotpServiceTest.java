
package esibuy.security.mfa;

import static org.junit.jupiter.api.Assertions.*;

import java.security.SecureRandom;
import java.util.Base64;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias del cifrado de secretos TOTP.
 *
 * Utiliza claves aleatorias de prueba, nunca claves reales.
 */
class CifradoTotpServiceTest {

    private static final String USUARIO_ID = "usuario-prueba";
    private static final String SECRETO_TOTP = "JBSWY3DPEHPK3PXP";

    private CifradoTotpService servicio;

    @BeforeEach
    void preparar() {
        byte[] clave = new byte[32];
        new SecureRandom().nextBytes(clave);

        String claveBase64 =
                Base64.getEncoder().encodeToString(clave);

        servicio = new CifradoTotpService(claveBase64);
    }

    @Test
    void debeCifrarYDescifrarCorrectamente() {
        SecretoTotpCifrado cifrado =
                servicio.cifrar(USUARIO_ID, SECRETO_TOTP);

        String recuperado = servicio.descifrar(
                USUARIO_ID,
                cifrado.secretoCifrado(),
                cifrado.vectorInicializacion()
        );

        assertEquals(SECRETO_TOTP, recuperado);
        assertNotEquals(SECRETO_TOTP, cifrado.secretoCifrado());
    }

    @Test
    void debeGenerarVectoresDistintosEnCadaCifrado() {
        SecretoTotpCifrado primero =
                servicio.cifrar(USUARIO_ID, SECRETO_TOTP);

        SecretoTotpCifrado segundo =
                servicio.cifrar(USUARIO_ID, SECRETO_TOTP);

        assertNotEquals(
                primero.vectorInicializacion(),
                segundo.vectorInicializacion()
        );

        assertNotEquals(
                primero.secretoCifrado(),
                segundo.secretoCifrado()
        );
    }

    @Test
        void debeRechazarDescifradoDeOtroUsuario() {
        SecretoTotpCifrado cifrado =
                servicio.cifrar(USUARIO_ID, SECRETO_TOTP);

        String secretoCifrado = cifrado.secretoCifrado();
        String vectorInicializacion = cifrado.vectorInicializacion();

        assertThrows(
                IllegalStateException.class,
                () -> servicio.descifrar(
                        "otro-usuario",
                        secretoCifrado,
                        vectorInicializacion
                )
        );
        }

    @Test
        void debeDetectarManipulacionDelSecretoCifrado() {
        SecretoTotpCifrado cifrado =
                servicio.cifrar(USUARIO_ID, SECRETO_TOTP);

        byte[] contenido = Base64.getDecoder()
                .decode(cifrado.secretoCifrado());

        // Alteramos un byte de la etiqueta de autenticación.
        contenido[contenido.length - 1] ^= 1;

        String manipulado = Base64.getEncoder()
                .encodeToString(contenido);

        String vectorInicializacion = cifrado.vectorInicializacion();

        assertThrows(
                IllegalStateException.class,
                () -> servicio.descifrar(
                        USUARIO_ID,
                        manipulado,
                        vectorInicializacion
                )
        );
        }

    @Test
    void debeRechazarOperacionesSinClaveConfigurada() {
        CifradoTotpService sinClave =
                new CifradoTotpService("");

        assertThrows(
                IllegalStateException.class,
                () -> sinClave.cifrar(USUARIO_ID, SECRETO_TOTP)
        );
    }

    @Test
    void debeRechazarClavesDeLongitudIncorrecta() {
        byte[] claveInvalida = new byte[16];

        String base64 = Base64.getEncoder()
                .encodeToString(claveInvalida);

        assertThrows(
                IllegalStateException.class,
                () -> new CifradoTotpService(base64)
        );
    }
}
