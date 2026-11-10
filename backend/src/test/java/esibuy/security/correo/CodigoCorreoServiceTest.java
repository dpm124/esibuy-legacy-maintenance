
package esibuy.security.correo;

import static org.junit.jupiter.api.Assertions.*;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas unitarias de generación y protección de OTP.
 */
class CodigoCorreoServiceTest {

    private static final String HASH_PROCESO = "a".repeat(64);
    private static final String OTRO_HASH = "b".repeat(64);
    private static final String CODIGO = "123456";
        private static final Pattern FORMATO_CODIGO = Pattern.compile("[0-9]{6}");

    private CodigoCorreoService servicio;

    @BeforeEach
    void preparar() {
        servicio = new CodigoCorreoService(generarClave());
    }

    @Test
    void debeGenerarCodigosDeSeisDigitos() {
        for (int i = 0; i < 100; i++) {
            assertTrue(
                    FORMATO_CODIGO.matcher(servicio.generarCodigo()).matches());
        }
    }

    @Test
    void debeVerificarCodigoCorrecto() {
        String verificador = servicio.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO);

        assertTrue(servicio.verificarCodigo(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO,
                verificador));
    }

    @Test
    void debeRechazarCodigoIncorrecto() {
        String verificador = servicio.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO);

        assertFalse(servicio.verificarCodigo(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                "654321",
                verificador));
    }

    @Test
    void debeRechazarCodigoDeOtroProceso() {
        String verificador = servicio.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO);

        assertFalse(servicio.verificarCodigo(
                OTRO_HASH,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO,
                verificador));
    }

    @Test
    void debeRechazarCodigoDeOtraFinalidad() {
        String verificador = servicio.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.VINCULACION_TOTP,
                CODIGO);

        assertFalse(servicio.verificarCodigo(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO,
                verificador));
    }

    @Test
    void debeDetectarVerificadorManipulado() {
        String verificador = servicio.generarVerificador(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO);

        byte[] bytes = Base64.getDecoder().decode(verificador);
        bytes[0] ^= 1;

        String manipulado =
                Base64.getEncoder().encodeToString(bytes);

        assertFalse(servicio.verificarCodigo(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                CODIGO,
                manipulado));
    }

    @Test
    void debeRechazarCodigosConFormatoInvalido() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.generarVerificador(
                        HASH_PROCESO,
                        FinalidadCodigoCorreo.TERCER_FACTOR,
                        "12345"));

        assertFalse(servicio.verificarCodigo(
                HASH_PROCESO,
                FinalidadCodigoCorreo.TERCER_FACTOR,
                "ABCDEF",
                "verificador"));
    }

    @Test
    void debeRechazarOperacionesSinClave() {
        CodigoCorreoService sinClave = new CodigoCorreoService("");

        assertThrows(IllegalStateException.class,
                sinClave::generarCodigo);

        assertThrows(IllegalStateException.class,
                () -> sinClave.generarVerificador(
                        HASH_PROCESO,
                        FinalidadCodigoCorreo.TERCER_FACTOR,
                        CODIGO));
    }

    @Test
    void debeRechazarClaveDeLongitudIncorrecta() {
        String claveInvalida = Base64.getEncoder()
                .encodeToString(new byte[16]);

        assertThrows(IllegalStateException.class,
                () -> new CodigoCorreoService(claveInvalida));
    }

    private static String generarClave() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);

        return Base64.getEncoder().encodeToString(bytes);
    }
}

