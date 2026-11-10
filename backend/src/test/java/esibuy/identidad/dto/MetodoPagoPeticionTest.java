package esibuy.identidad.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

/**
 * HU-11: reglas de formato de los datos de un método de pago nuevo (MetodoPagoPeticion), probadas directamente
 * con el validador de Bean Validation, sin arrancar Spring (mismo patrón que DireccionPeticionTest).
 *
 * Que estén los datos de cada familia, la marca de la tarjeta y la caducidad los comprueba el servicio
 * (MetodoPagoServiceTest), porque dependen del tipo elegido o de la fecha de hoy.
 */
class MetodoPagoPeticionTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    /**
     * Crea una petición con todos los datos bien escritos y uno de ellos cambiado.
     *
     * @param campo nombre del campo que se cambia ("ninguno" para no cambiar nada)
     * @param valor valor que se le pone
     * @return la petición
     */
    private static MetodoPagoPeticion conCampo(String campo, String valor) {
        return new MetodoPagoPeticion(
                "codigoTipo".equals(campo) ? valor : "VISA",
                "titular".equals(campo) ? valor : "Laura García López",
                "numeroTarjeta".equals(campo) ? valor : "4242 4242 4242 4242",
                "caducidad".equals(campo) ? valor : "08/30",
                "cvc".equals(campo) ? valor : "123",
                "telefono".equals(campo) ? valor : "612 345 678",
                "correo".equals(campo) ? valor : "laura.garcia@example.com",
                "iban".equals(campo) ? valor : "ES91 2100 0418 4502 0005 1332");
    }

    /**
     * Comprueba que la petición tiene un único error, en ese campo y con ese mensaje.
     *
     * @param peticion petición que se valida
     * @param campo    campo que tiene que tener el error
     * @param mensaje  mensaje que tiene que dar
     */
    private static void unErrorEn(MetodoPagoPeticion peticion, String campo, String mensaje) {
        Set<ConstraintViolation<MetodoPagoPeticion>> errores = VALIDADOR.validate(peticion);
        assertThat(errores).hasSize(1);
        ConstraintViolation<MetodoPagoPeticion> error = errores.iterator().next();
        assertThat(error.getPropertyPath()).hasToString(campo);
        assertThat(error.getMessage()).isEqualTo(mensaje);
    }

    @Test
    @DisplayName("Un método con todos sus datos bien escritos no tiene ningún error")
    void peticionBienEscrita_noTieneErrores() {
        assertThat(VALIDADOR.validate(conCampo("ninguno", null))).isEmpty();
    }

    @ParameterizedTest(name = "{0} = «{1}»")
    @DisplayName("También valen otras formas correctas de escribir cada dato")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "titular       | María-José O'Neill",
        "numeroTarjeta | 4242424242424242",
        "caducidad     | 12/39",
        "telefono      | 712345678",
        "correo        | ana.belen@correo.es",
        "iban          | ES9121000418450200051332",
    })
    void otrasFormasCorrectas_noTienenErrores(String campo, String valor) {
        assertThat(VALIDADOR.validate(conCampo(campo, valor))).isEmpty();
    }

    @ParameterizedTest(name = "{0} = «{1}»")
    @DisplayName("Cada dato mal escrito da un único error, en su campo y con su mensaje")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "titular       | Laura 2                       | Titular no válido: solo letras. Ej.: Laura García",
        "titular       | L                             | Titular no válido: solo letras. Ej.: Laura García",
        "numeroTarjeta | 4242 4242 4242                | Número de tarjeta no válido: 16 cifras",
        "numeroTarjeta | 4242-4242-4242-4242           | Número de tarjeta no válido: 16 cifras",
        "numeroTarjeta | mi tarjeta azul               | Número de tarjeta no válido: 16 cifras",
        "caducidad     | 13/30                         | Caducidad no válida. Ej.: 08/30",
        "caducidad     | cuando sea                    | Caducidad no válida. Ej.: 08/30",
        "cvc           | 12                            | CVC no válido: 3 cifras",
        "cvc           | 12a                           | CVC no válido: 3 cifras",
        "telefono      | 512 345 678                   | Móvil no válido. Ej.: 612 345 678",
        "telefono      | 61234567                      | Móvil no válido. Ej.: 612 345 678",
        "correo        | sin arroba                    | Correo no válido. Ej.: nombre@correo.com",
        "correo        | laura@correo                  | Correo no válido. Ej.: nombre@correo.com",
        "iban          | FR76 3000 6000 0112 3456 7890 189 | IBAN español no válido: ES y 22 cifras",
        "iban          | ES91 2100 0418                | IBAN español no válido: ES y 22 cifras",
    })
    void datoMalEscrito_daUnErrorEnSuCampo(String campo, String valor, String mensaje) {
        unErrorEn(conCampo(campo, valor), campo, mensaje);
    }

    @Test
    @DisplayName("Sin elegir tipo da un único error: «Elige un método de pago»")
    void sinTipo_daUnError() {
        unErrorEn(conCampo("codigoTipo", "  "), "codigoTipo", "Elige un método de pago");
    }

    @Test
    @DisplayName("Los datos que no se han escrito no dan error aquí: los que faltan los avisa el servicio")
    void datosVacios_noDanErrorDeFormato() {
        MetodoPagoPeticion soloBizum = new MetodoPagoPeticion("BIZUM", null, null, null, null, "612345678", "", null);

        assertThat(VALIDADOR.validate(soloBizum)).isEmpty();
    }

    @Test
    @DisplayName("Los espacios de los extremos se quitan antes de comprobar nada")
    void espaciosDeLosExtremos_seQuitan() {
        MetodoPagoPeticion peticion = conCampo("caducidad", "  08/30 ");

        assertThat(peticion.caducidad()).isEqualTo("08/30");
        assertThat(VALIDADOR.validate(peticion)).isEmpty();
    }

    @Test
    @DisplayName("Titular de 100 letras sí; de 101, no (es lo que cabe en la base de datos)")
    void titularDemasiadoLargo_daUnError() {
        assertThat(VALIDADOR.validate(conCampo("titular", "L".repeat(100)))).isEmpty();
        unErrorEn(conCampo("titular", "L".repeat(101)), "titular", "El titular no puede superar los 100 caracteres");
    }
}
