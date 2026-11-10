package esibuy.identidad.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.UnaryOperator;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import esibuy.identidad.dto.MetodoPagoRespuesta;
import esibuy.identidad.dto.TipoMetodoPagoRespuesta;
import esibuy.identidad.model.CategoriaMetodoPago;
import esibuy.identidad.model.MetodoPago;
import esibuy.identidad.model.TipoMetodoPago;
import esibuy.security.cifrado.CifradoDatos;

/**
 * HU-10: "el sistema muestra el tipo y una descripción de cada método, sin exponer datos sensibles".
 * Estas pruebas comprueban qué sale del backend de cada categoría y que nunca sale un dato completo.
 * HU-11: además, qué recibe el desplegable de cada tipo de la plataforma.
 */
class MetodoPagoMapperTest {

    private static final String ID_CLIENTE = "6650f1a2b3c4d5e6f7a8b9c0";
    /** Para los métodos sin datos cifrados: deja cada dato igual. */
    private static final UnaryOperator<String> SIN_CIFRAR = UnaryOperator.identity();
    /** Cifrado real con una clave de prueba (32 bytes en Base64). */
    private static final CifradoDatos CIFRADO = new CifradoDatos("AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=");
    private static final TipoMetodoPago VISA = new TipoMetodoPago("VISA", "Visa", CategoriaMetodoPago.TARJETA,
            "/imagenes/metodos-pago/visa.svg", 1);
    private static final TipoMetodoPago BIZUM = new TipoMetodoPago("BIZUM", "Bizum", CategoriaMetodoPago.BIZUM,
            "/imagenes/metodos-pago/bizum.svg", 4);
    private static final TipoMetodoPago PAYPAL = new TipoMetodoPago("PAYPAL", "PayPal",
            CategoriaMetodoPago.CARTERA_DIGITAL, "/imagenes/metodos-pago/paypal.svg", 4);
    private static final TipoMetodoPago GOOGLE_PAY = new TipoMetodoPago("GOOGLE_PAY", "Google Pay",
            CategoriaMetodoPago.CARTERA_DIGITAL, "/imagenes/metodos-pago/google-pay.svg", 5);
    private static final TipoMetodoPago CUENTA = new TipoMetodoPago("CUENTA_BANCARIA", "Cuenta bancaria",
            CategoriaMetodoPago.CUENTA_BANCARIA, "/imagenes/metodos-pago/cuenta-bancaria.svg", 6);

    @Test
    @DisplayName("Tarjeta: tipo, logo, titular, caducidad y solo «•••• 4242»")
    void tarjeta_seMuestraConSusUltimasCifras() {
        MetodoPago tarjeta = MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura García López", "4242424242424242", "12/28");

        MetodoPagoRespuesta respuesta = MetodoPagoMapper.aRespuesta(tarjeta, VISA, SIN_CIFRAR);

        assertThat(respuesta.codigoTipo()).isEqualTo("VISA");
        assertThat(respuesta.tipo()).isEqualTo("Visa");
        assertThat(respuesta.categoria()).isEqualTo("TARJETA");
        assertThat(respuesta.logo()).isEqualTo("/imagenes/metodos-pago/visa.svg");
        assertThat(respuesta.titular()).isEqualTo("Laura García López");
        assertThat(respuesta.detalle()).isEqualTo("•••• 4242");
        assertThat(respuesta.caducidad()).isEqualTo("12/28");
    }

    @Test
    @DisplayName("Bizum: del teléfono solo se ven las 3 últimas cifras")
    void bizum_ocultaElTelefono() {
        MetodoPagoRespuesta respuesta = MetodoPagoMapper.aRespuesta(
                MetodoPago.bizum(ID_CLIENTE, BIZUM, "+34 612 345 678"), BIZUM, SIN_CIFRAR);

        assertThat(respuesta.detalle()).isEqualTo("••• ••• 678").doesNotContain("612");
        assertThat(respuesta.categoria()).isEqualTo("BIZUM");
    }

    @Test
    @DisplayName("PayPal y Google Pay (carteras digitales): del correo solo se ven la primera letra y el dominio")
    void carterasDigitales_ocultanElCorreo() {
        MetodoPagoRespuesta paypal = MetodoPagoMapper.aRespuesta(
                MetodoPago.carteraDigital(ID_CLIENTE, PAYPAL, "laura.garcia@example.com"), PAYPAL, SIN_CIFRAR);
        MetodoPagoRespuesta googlePay = MetodoPagoMapper.aRespuesta(
                MetodoPago.carteraDigital(ID_CLIENTE, GOOGLE_PAY, "laura.lopez@example.org"), GOOGLE_PAY, SIN_CIFRAR);

        assertThat(paypal.detalle()).isEqualTo("l•••@example.com").doesNotContain("garcia");
        assertThat(googlePay.detalle()).isEqualTo("l•••@example.org").doesNotContain("lopez");
        assertThat(googlePay.tipo()).isEqualTo("Google Pay");
        assertThat(googlePay.categoria()).isEqualTo("CARTERA_DIGITAL");
        assertThat(googlePay.logo()).isEqualTo("/imagenes/metodos-pago/google-pay.svg");
    }

    @Test
    @DisplayName("Cuenta bancaria: del IBAN solo se ven el país y las 4 últimas cifras")
    void cuentaBancaria_ocultaElIban() {
        MetodoPagoRespuesta respuesta = MetodoPagoMapper.aRespuesta(MetodoPago.cuentaBancaria(ID_CLIENTE, CUENTA,
                "Laura García López", "ES91 2100 0418 4502 0005 1332", SIN_CIFRAR), CUENTA, SIN_CIFRAR);

        assertThat(respuesta.detalle()).isEqualTo("ES•• •••• 1332").doesNotContain("2100");
        assertThat(respuesta.titular()).isEqualTo("Laura García López");
    }

    @Test
    @DisplayName("Si su tipo ya no existe en la plataforma, el método se sigue viendo, sin logo")
    void tipoDesaparecido_seMuestraConSuNombreGuardado() {
        MetodoPago tarjeta = MetodoPago.tarjeta(ID_CLIENTE, VISA, "Laura", "4242 4242 4242 4242", "12/28");

        MetodoPagoRespuesta respuesta = MetodoPagoMapper.aRespuesta(tarjeta, null, SIN_CIFRAR);

        assertThat(respuesta.tipo()).isEqualTo("Visa");
        assertThat(respuesta.logo()).isNull();
        assertThat(respuesta.categoria()).isNull();
        assertThat(respuesta.detalle()).isEqualTo("•••• 4242");
    }

    @Test
    @DisplayName("Datos raros o vacíos: se ocultan enteros o no se enseña nada, nunca se exponen")
    void datosRaros_nuncaSeExponen() {
        // Texto libre sin formato reconocible: se oculta entero
        assertThat(MetodoPagoMapper.ocultarCorreo("lauragarcia")).isEqualTo("••••");
        // Tan cortos que enseñar el final sería enseñarlos enteros
        assertThat(MetodoPagoMapper.ocultarTelefono("612")).isEqualTo("••••");
        assertThat(MetodoPagoMapper.ocultarIban("ES12")).isEqualTo("••••");
        // Sin dato no hay nada que enseñar
        assertThat(MetodoPagoMapper.ocultarCorreo("   ")).isNull();
        assertThat(MetodoPagoMapper.ocultarTelefono(null)).isNull();
        assertThat(MetodoPagoMapper.ocultarIban(null)).isNull();
        assertThat(MetodoPagoMapper.ocultarTarjeta(null)).isNull();
    }

    @Test
    @DisplayName("HU-11: cada tipo llega al desplegable con su código, nombre, categoría y logo")
    void tipo_llegaAlDesplegableConSuCategoriaYLogo() {
        TipoMetodoPagoRespuesta respuesta = MetodoPagoMapper.aTipoRespuesta(GOOGLE_PAY);

        assertThat(respuesta.codigo()).isEqualTo("GOOGLE_PAY");
        assertThat(respuesta.nombre()).isEqualTo("Google Pay");
        assertThat(respuesta.categoria()).isEqualTo("CARTERA_DIGITAL");
        assertThat(respuesta.logo()).isEqualTo("/imagenes/metodos-pago/google-pay.svg");
    }

    @Test
    @DisplayName("Cuenta bancaria cifrada: se descifra en el servidor solo para ocultarla; el IBAN entero no sale nunca")
    void cuentaBancariaCifrada_seDescifraParaOcultarla() {
        MetodoPago guardada = MetodoPago.cuentaBancaria(ID_CLIENTE, CUENTA, "Laura García López",
                "ES91 2100 0418 4502 0005 1332", CIFRADO::cifrar);

        MetodoPagoRespuesta respuesta = MetodoPagoMapper.aRespuesta(guardada, CUENTA, CIFRADO::descifrar);

        assertThat(respuesta.titular()).isEqualTo("Laura García López");
        assertThat(respuesta.detalle()).isEqualTo("ES•• •••• 1332");
    }

    @Test
    @DisplayName("Si la cuenta no se puede descifrar (otra clave), se ve solo con sus últimas cifras y sin titular")
    void cuentaBancariaQueNoSePuedeDescifrar_seVeConSusUltimasCifras() {
        MetodoPago guardada = MetodoPago.cuentaBancaria(ID_CLIENTE, CUENTA, "Laura García López",
                "ES91 2100 0418 4502 0005 1332", CIFRADO::cifrar);
        CifradoDatos otraClave = new CifradoDatos("HxweHRwbGhkYFxYVFBMSERAPDg0MCwoJCAcGBQQDAgE=");

        MetodoPagoRespuesta respuesta = MetodoPagoMapper.aRespuesta(guardada, CUENTA, otraClave::descifrar);

        assertThat(respuesta.detalle()).isEqualTo("•••• 1332");
        assertThat(respuesta.titular()).isNull();
    }
}
