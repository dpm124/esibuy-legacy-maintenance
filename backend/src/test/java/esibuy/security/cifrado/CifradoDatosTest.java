package esibuy.security.cifrado;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Pruebas del cifrado de datos sensibles (IBAN y titular de las cuentas bancarias).
 * Se usa una clave de prueba: la de verdad está en application.properties o en la variable ESIBUY_CLAVE_CIFRADO.
 */
class CifradoDatosTest {

    /** 32 bytes (0, 1, 2… 31) en Base64. */
    private static final String CLAVE = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
    /** Otros 32 bytes distintos. */
    private static final String OTRA_CLAVE = "HxweHRwbGhkYFxYVFBMSERAPDg0MCwoJCAcGBQQDAgE=";
    private static final String IBAN = "ES91 2100 0418 4502 0005 1332";

    private final CifradoDatos cifrado = new CifradoDatos(CLAVE);

    @Test
    @DisplayName("Lo cifrado se puede descifrar y vuelve igual, también con tildes y ñ")
    void cifrarYDescifrar_devuelveElMismoTexto() {
        assertThat(cifrado.descifrar(cifrado.cifrar(IBAN))).isEqualTo(IBAN);
        assertThat(cifrado.descifrar(cifrado.cifrar("Íñigo Peña Muñoz"))).isEqualTo("Íñigo Peña Muñoz");
    }

    @Test
    @DisplayName("En la base de datos no se puede leer el dato, y cifrar dos veces da textos distintos")
    void cifrado_noSeLeeYCambiaCadaVez() {
        String primero = cifrado.cifrar(IBAN);
        String segundo = cifrado.cifrar(IBAN);

        assertThat(primero).startsWith(CifradoDatos.PREFIJO).doesNotContain("2100").doesNotContain("1332");
        // IV aleatorio: no se puede saber si dos clientes tienen el mismo IBAN
        assertThat(primero).isNotEqualTo(segundo);
    }

    @Test
    @DisplayName("Un dato guardado antes de cifrar se sigue leyendo, y null sigue siendo null")
    void datoSinCifrarONull_seDevuelveIgual() {
        assertThat(cifrado.descifrar(IBAN)).isEqualTo(IBAN);
        assertThat(cifrado.descifrar(null)).isNull();
        assertThat(cifrado.cifrar(null)).isNull();
    }

    @Test
    @DisplayName("Con otra clave, o si alguien toca el dato cifrado, no se descifra (devuelve null)")
    void otraClaveODatoManipulado_noSeDescifra() {
        String guardado = cifrado.cifrar(IBAN);

        assertThat(new CifradoDatos(OTRA_CLAVE).descifrar(guardado)).isNull();
        // Se cambia el último carácter: GCM detecta que el dato ya no es el original
        String manipulado = guardado.substring(0, guardado.length() - 2)
                + (guardado.charAt(guardado.length() - 2) == 'A' ? 'B' : 'A') + guardado.charAt(guardado.length() - 1);
        assertThat(cifrado.descifrar(manipulado)).isNull();
        assertThat(cifrado.descifrar(CifradoDatos.PREFIJO + "esto no es Base64 ###")).isNull();
    }

    @Test
    @DisplayName("Una clave que no es Base64 o no mide 32 bytes no deja arrancar la aplicación")
    void claveNoValida_falla() {
        assertThatThrownBy(() -> new CifradoDatos("esto no es una clave")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new CifradoDatos("AAECAwQFBgcICQoLDA0ODw==")).isInstanceOf(IllegalStateException.class);
    }
}
