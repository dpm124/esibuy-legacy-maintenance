
package esibuy.security.mfa;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import java.util.OptionalLong;

import org.junit.jupiter.api.Test;

/**
 * Pruebas del algoritmo TOTP según RFC 6238.
 */
class TotpServiceTest {

    private static final String SECRETO_RFC =
            "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ";

    private final TotpService servicio = new TotpService();

    @Test
    void debeGenerarSecretosAleatoriosBase32() {
        String primero = servicio.generarSecreto();
        String segundo = servicio.generarSecreto();

        assertTrue(primero.matches("[A-Z2-7]{32}"));
        assertTrue(segundo.matches("[A-Z2-7]{32}"));
        assertNotEquals(primero, segundo);
    }

    @Test
    void debeValidarVectoresOficialesRfc6238() {
        comprobarVector(59L, "287082");
        comprobarVector(1111111109L, "081804");
        comprobarVector(1111111111L, "050471");
        comprobarVector(1234567890L, "005924");
        comprobarVector(2000000000L, "279037");
        comprobarVector(20000000000L, "353130");
    }

    @Test
    void debeRechazarCodigosIncorrectos() {
        assertTrue(servicio.buscarPeriodoValido(
                SECRETO_RFC,
                "000000",
                Instant.ofEpochSecond(59)
        ).isEmpty());
    }

    @Test
    void debeRechazarCodigosConFormatoInvalido() {
        Instant ahora = Instant.ofEpochSecond(59);

        assertTrue(servicio.buscarPeriodoValido(
                SECRETO_RFC, "12345", ahora).isEmpty());

        assertTrue(servicio.buscarPeriodoValido(
                SECRETO_RFC, "12A456", ahora).isEmpty());

        assertTrue(servicio.buscarPeriodoValido(
                SECRETO_RFC, "1234567", ahora).isEmpty());
    }

    @Test
    void debeAceptarUnPeriodoAnteriorOPosterior() {
        assertEquals(
                OptionalLong.of(1L),
                servicio.buscarPeriodoValido(
                        SECRETO_RFC,
                        "287082",
                        Instant.ofEpochSecond(60))
        );

        assertEquals(
                OptionalLong.of(1L),
                servicio.buscarPeriodoValido(
                        SECRETO_RFC,
                        "287082",
                        Instant.ofEpochSecond(29))
        );
    }

    @Test
    void debeRechazarCodigosFueraDeVentana() {
        assertTrue(servicio.buscarPeriodoValido(
                SECRETO_RFC,
                "287082",
                Instant.ofEpochSecond(90)
        ).isEmpty());
    }

    @Test
    void debeRechazarSecretosInvalidos() {
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.buscarPeriodoValido(
                        "SECRETO_INVALIDO",
                        "123456",
                        Instant.now())
        );
    }

    private void comprobarVector(
            long segundos, String codigoEsperado) {

        OptionalLong resultado = servicio.buscarPeriodoValido(
                SECRETO_RFC,
                codigoEsperado,
                Instant.ofEpochSecond(segundos)
        );

        assertEquals(
                OptionalLong.of(segundos / 30),
                resultado
        );
    }
}
