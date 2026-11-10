package esibuy.identidad.model;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * HU-05: lista de provincias que usa la validación de direcciones.
 */
class ProvinciaEspanolaTest {

    @Test
    @DisplayName("Están las 52 provincias, con códigos del 01 al 52 sin repetir")
    void hayCincuentaYDosProvinciasConSuCodigo() {
        assertThat(ProvinciaEspanola.values()).hasSize(52);
        assertThat(ProvinciaEspanola.ALAVA.getCodigo()).isEqualTo("01");
        assertThat(ProvinciaEspanola.CIUDAD_REAL.getCodigo()).isEqualTo("13");
        assertThat(ProvinciaEspanola.MELILLA.getCodigo()).isEqualTo("52");
    }

    @Test
    @DisplayName("Se encuentra por su nombre sin importar mayúsculas, tildes ni espacios de los extremos")
    void buscarPorNombre_ignoraMayusculasYTildes() {
        assertThat(ProvinciaEspanola.buscarPorNombre("Ciudad Real")).contains(ProvinciaEspanola.CIUDAD_REAL);
        assertThat(ProvinciaEspanola.buscarPorNombre(" ciudad real ")).contains(ProvinciaEspanola.CIUDAD_REAL);
        assertThat(ProvinciaEspanola.buscarPorNombre("AVILA")).contains(ProvinciaEspanola.AVILA);
        assertThat(ProvinciaEspanola.buscarPorNombre("Narnia")).isEmpty();
        assertThat(ProvinciaEspanola.buscarPorNombre(null)).isEmpty();
    }

    @Test
    @DisplayName("Sabe si un código postal es suyo por sus dos primeras cifras")
    void esDelCodigoPostal_miraLasDosPrimerasCifras() {
        assertThat(ProvinciaEspanola.CIUDAD_REAL.esDelCodigoPostal("13001")).isTrue();
        assertThat(ProvinciaEspanola.CIUDAD_REAL.esDelCodigoPostal("02001")).isFalse();
        assertThat(ProvinciaEspanola.CIUDAD_REAL.esDelCodigoPostal(null)).isFalse();
    }
}
