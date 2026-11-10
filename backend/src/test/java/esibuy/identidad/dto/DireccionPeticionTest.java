package esibuy.identidad.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;

/**
 * HU-05: reglas de los datos de una dirección nueva (DireccionPeticion), probadas directamente con el
 * validador de Bean Validation, sin arrancar Spring (mismo patrón que ProductoCrearDtoTest).
 *
 * En las tablas cada fila es un caso: calle | número | piso | código postal | ciudad | provincia.
 * Un hueco vacío entre dos | es "sin piso" (null).
 */
class DireccionPeticionTest {

    private static final Validator VALIDADOR = Validation.buildDefaultValidatorFactory().getValidator();

    /** Mensaje que debe salir según el dato que no cumple la regla. */
    private static final Map<String, String> MENSAJE_POR_CAMPO = Map.of(
            "calle", DireccionPeticion.MENSAJE_CALLE,
            "numero", DireccionPeticion.MENSAJE_NUMERO,
            "pisoPuerta", DireccionPeticion.MENSAJE_PISO,
            "codigoPostal", DireccionPeticion.MENSAJE_CODIGO_POSTAL,
            "ciudad", DireccionPeticion.MENSAJE_CIUDAD,
            "provinciaDeLaLista", "Elige una provincia de la lista",
            "codigoPostalDeLaProvincia", "El código postal no corresponde a la provincia elegida");

    @ParameterizedTest(name = "{0}, {1} · {3} {4} ({5})")
    @DisplayName("Direcciones bien escritas: no tienen ningún error")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        "Calle Toledo | 12 | 3º B | 13001 | Ciudad Real | Ciudad Real",
        "C/ Mayor | s/n | | 28080 | Madrid | Madrid",
        "Carrer de l'Eixample | 25 B | Esc. 2, 5º Izda. | 08001 | L'Hospitalet de Llobregat | Barcelona",
        "Avenida de los Reyes Católicos | 108 | Bajo | 02001 | Albacete | albacete",
        "Calle 2 de Mayo | 7A | | 01000 | Vitoria-Gasteiz | Álava",
    })
    void direccionesValidas_noTienenErrores(String calle, String numero, String piso, String codigoPostal,
                                            String ciudad, String provincia) {
        DireccionPeticion peticion = new DireccionPeticion(calle, numero, piso, codigoPostal, ciudad, provincia);

        assertThat(VALIDADOR.validate(peticion)).isEmpty();
    }

    @ParameterizedTest(name = "{6}: {0} | {1} | {2} | {3} | {4} | {5}")
    @DisplayName("Cada dato mal escrito da exactamente un error, en su campo y con su mensaje")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
        // La calle empieza por número / tiene símbolos / tiene menos de 3 letras
        "123 Calle | 12 | | 13001 | Ciudad Real | Ciudad Real | calle",
        "Calle @Toledo | 12 | | 13001 | Ciudad Real | Ciudad Real | calle",
        "Ca | 12 | | 13001 | Ciudad Real | Ciudad Real | calle",
        // El número tiene letras, es 0 o es un rango
        "Calle Toledo | abc | | 13001 | Ciudad Real | Ciudad Real | numero",
        "Calle Toledo | 0 | | 13001 | Ciudad Real | Ciudad Real | numero",
        "Calle Toledo | 12-14 | | 13001 | Ciudad Real | Ciudad Real | numero",
        // El piso tiene símbolos
        "Calle Toledo | 12 | #3 | 13001 | Ciudad Real | Ciudad Real | pisoPuerta",
        // El código postal tiene letras, cifras de menos o no es español
        "Calle Toledo | 12 | | 13A01 | Ciudad Real | Ciudad Real | codigoPostal",
        "Calle Toledo | 12 | | 1300 | Ciudad Real | Ciudad Real | codigoPostal",
        "Calle Toledo | 12 | | 99999 | Ciudad Real | Ciudad Real | codigoPostal",
        // La ciudad tiene números o símbolos
        "Calle Toledo | 12 | | 13001 | Ciudad Real 2 | Ciudad Real | ciudad",
        "Calle Toledo | 12 | | 13001 | Madrid! | Ciudad Real | ciudad",
        // La provincia no existe
        "Calle Toledo | 12 | | 13001 | Ciudad Real | Narnia | provinciaDeLaLista",
        // El código postal es de otra provincia (02 = Albacete)
        "Calle Toledo | 12 | | 02001 | Ciudad Real | Ciudad Real | codigoPostalDeLaProvincia",
    })
    void datoMalEscrito_daUnErrorEnSuCampo(String calle, String numero, String piso, String codigoPostal,
                                           String ciudad, String provincia, String campoConError) {
        DireccionPeticion peticion = new DireccionPeticion(calle, numero, piso, codigoPostal, ciudad, provincia);

        Set<ConstraintViolation<DireccionPeticion>> errores = VALIDADOR.validate(peticion);

        assertThat(errores).hasSize(1);
        ConstraintViolation<DireccionPeticion> error = errores.iterator().next();
        assertThat(error.getPropertyPath()).hasToString(campoConError);
        assertThat(error.getMessage()).isEqualTo(MENSAJE_POR_CAMPO.get(campoConError));
    }

    @Test
    @DisplayName("Un campo obligatorio vacío da un único error: que es obligatorio")
    void calleVacia_soloDiceQueEsObligatoria() {
        DireccionPeticion peticion = new DireccionPeticion("", "12", null, "13001", "Ciudad Real", "Ciudad Real");

        Set<ConstraintViolation<DireccionPeticion>> errores = VALIDADOR.validate(peticion);

        assertThat(errores).hasSize(1);
        assertThat(errores.iterator().next().getMessage()).isEqualTo("La calle es obligatoria");
    }
}
