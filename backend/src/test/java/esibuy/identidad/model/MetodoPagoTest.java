package esibuy.identidad.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.UnaryOperator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * HU-10/11: pruebas de cómo se crea un método de pago (MetodoPago.tarjeta, bizum, carteraDigital y cuentaBancaria).
 * Lo importante: de una tarjeta nunca se guarda el número entero, solo sus 4 últimas cifras.
 * HU-13: pruebas de cómo se modifica (modificarTarjeta y modificarCuentaBancaria).
 */
class MetodoPagoTest {

    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";
    private static final TipoMetodoPago VISA = new TipoMetodoPago("VISA", "Visa", CategoriaMetodoPago.TARJETA,
            "/imagenes/metodos-pago/visa.svg", 1);

    @Test
    @DisplayName("De una tarjeta solo se guardan las 4 últimas cifras, nunca el número entero")
    void tarjeta_guardaSoloLasUltimasCifras() {
        MetodoPago tarjeta = MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura García López", "4242 4242 4242 1881", "03/29");

        assertThat(tarjeta.getUltimosDigitos()).isEqualTo("1881");
        assertThat(tarjeta.getCodigoTipo()).isEqualTo("VISA");
        assertThat(tarjeta.getTipo()).isEqualTo("Visa");
        assertThat(tarjeta.getUsuarioId()).isEqualTo(ID_CLIENTE);
        assertThat(tarjeta.getFechaCreacion()).isNotNull();
        // Ningún dato guardado contiene el número completo
        assertThat(tarjeta.getTelefono()).isNull();
        assertThat(tarjeta.getIban()).isNull();
    }

    @Test
    @DisplayName("Bizum y la cuenta bancaria guardan sus últimas cifras para reconocerlos al pagar")
    void bizumYCuenta_guardanSusUltimasCifras() {
        TipoMetodoPago bizum = new TipoMetodoPago("BIZUM", "Bizum", CategoriaMetodoPago.BIZUM, "/b.svg", 4);
        TipoMetodoPago cuenta = new TipoMetodoPago("CUENTA_BANCARIA", "Cuenta bancaria",
                CategoriaMetodoPago.CUENTA_BANCARIA, "/c.svg", 6);

        assertThat(MetodoPago.bizum(ID_CLIENTE, bizum, "+34 612 345 678").getUltimosDigitos()).isEqualTo("678");
        assertThat(MetodoPago.cuentaBancaria(ID_CLIENTE, cuenta, "Laura", "ES91 2100 0418 4502 0005 1332",
                UnaryOperator.identity()).getUltimosDigitos()).isEqualTo("1332");
    }

    @Test
    @DisplayName("La cuenta bancaria guarda el titular y el IBAN cifrados, y sus 4 últimas cifras en claro")
    void cuentaBancaria_guardaTitularEIbanCifrados() {
        TipoMetodoPago cuenta = new TipoMetodoPago("CUENTA_BANCARIA", "Cuenta bancaria",
                CategoriaMetodoPago.CUENTA_BANCARIA, "/c.svg", 6);
        // Un "cifrado" de prueba que se ve a simple vista: lo importante es que se usa en los dos datos
        UnaryOperator<String> cifrar = texto -> "CIFRADO(" + texto + ")";

        MetodoPago guardada = MetodoPago.cuentaBancaria(ID_CLIENTE, cuenta, "Laura García",
                "ES91 2100 0418 4502 0005 1332", cifrar);

        assertThat(guardada.getTitular()).isEqualTo("CIFRADO(Laura García)");
        assertThat(guardada.getIban()).isEqualTo("CIFRADO(ES91 2100 0418 4502 0005 1332)");
        // Las últimas cifras salen del IBAN en claro (no del cifrado): las necesita la pantalla de compra
        assertThat(guardada.getUltimosDigitos()).isEqualTo("1332");
    }

    @Test
    @DisplayName("Una cartera digital (Google Pay) solo guarda el correo y un número sin cifras no deja últimas cifras")
    void carteraDigitalYNumerosSinCifras() {
        TipoMetodoPago googlePay = new TipoMetodoPago("GOOGLE_PAY", "Google Pay", CategoriaMetodoPago.CARTERA_DIGITAL,
                "/g.svg", 5);

        MetodoPago cartera = MetodoPago.carteraDigital(ID_CLIENTE, googlePay, "laura.lopez@example.org");
        assertThat(cartera.getCorreo()).isEqualTo("laura.lopez@example.org");
        assertThat(cartera.getTipo()).isEqualTo("Google Pay");
        assertThat(cartera.getUltimosDigitos()).isNull();
        // El modelo no comprueba formatos (lo hacen MetodoPagoPeticion y el servicio): si no hay cifras, no se inventa nada
        assertThat(MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura", "sin número", "12/28").getUltimosDigitos()).isNull();
    }

    // ---- HU-13: modificar ----

    @Test
    @DisplayName("HU-13: modificar una tarjeta conserva su tipo, su dueño y su fecha; sin número nuevo, también sus cifras")
    void modificarTarjeta_conservaLoQueNoCambia() {
        MetodoPago tarjeta = MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura García López", "4242 4242 4242 1881", "03/29");
        var creada = tarjeta.getFechaCreacion();

        MetodoPago modificada = tarjeta.modificarTarjeta("Laura García", null, "08/31");

        assertThat(modificada).isSameAs(tarjeta);
        assertThat(tarjeta.getTitular()).isEqualTo("Laura García");
        assertThat(tarjeta.getCaducidad()).isEqualTo("08/31");
        assertThat(tarjeta.getUltimosDigitos()).isEqualTo("1881");
        assertThat(tarjeta.getCodigoTipo()).isEqualTo("VISA");
        assertThat(tarjeta.getUsuarioId()).isEqualTo(ID_CLIENTE);
        assertThat(tarjeta.getFechaCreacion()).isEqualTo(creada);

        // Con número nuevo, solo cambian sus 4 últimas cifras (el número entero no se guarda)
        tarjeta.modificarTarjeta("Laura García", "4000 0566 5566 5556", "08/31");
        assertThat(tarjeta.getUltimosDigitos()).isEqualTo("5556");
    }

    @Test
    @DisplayName("HU-13: modificar una cuenta bancaria vuelve a cifrar el titular; sin IBAN nuevo conserva el suyo")
    void modificarCuentaBancaria_cifraElTitularYConservaElIban() {
        TipoMetodoPago cuenta = new TipoMetodoPago("CUENTA_BANCARIA", "Cuenta bancaria",
                CategoriaMetodoPago.CUENTA_BANCARIA, "/c.svg", 6);
        UnaryOperator<String> cifrar = texto -> "CIFRADO(" + texto + ")";
        MetodoPago guardada = MetodoPago.cuentaBancaria(ID_CLIENTE, cuenta, "Laura García",
                "ES91 2100 0418 4502 0005 1332", cifrar);

        guardada.modificarCuentaBancaria("Laura García López", null, cifrar);

        assertThat(guardada.getTitular()).isEqualTo("CIFRADO(Laura García López)");
        assertThat(guardada.getIban()).isEqualTo("CIFRADO(ES91 2100 0418 4502 0005 1332)");
        assertThat(guardada.getUltimosDigitos()).isEqualTo("1332");

        // Con IBAN nuevo: se cifra y sus últimas cifras salen del IBAN en claro
        guardada.modificarCuentaBancaria("Laura García López", "ES76 2077 0024 0031 0257 5766", cifrar);
        assertThat(guardada.getIban()).isEqualTo("CIFRADO(ES76 2077 0024 0031 0257 5766)");
        assertThat(guardada.getUltimosDigitos()).isEqualTo("5766");
    }
}
