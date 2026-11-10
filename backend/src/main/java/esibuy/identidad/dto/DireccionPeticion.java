package esibuy.identidad.dto;

import esibuy.identidad.model.ProvinciaEspanola;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * HU-05: datos de una dirección nueva tal y como llegan del formulario "Añadir dirección" (JSON del POST).
 *
 * Las anotaciones son las reglas de Bean Validation: con {@code @Valid} en el controlador, Spring las
 * comprueba antes de llamar al servicio y, si alguna falla, responde 400 con el mensaje de la regla
 * (lo hace ManejadorGlobalExcepciones). El formulario de Angular comprueba las mismas reglas
 * (frontend/.../formulario-direccion/reglas-direccion.ts) para avisar al momento, pero la comprobación
 * que de verdad protege es esta, porque cualquiera puede llamar a la API sin pasar por la web.
 *
 * Resumen de las reglas:
 *  - calle: empieza por letra, al menos 3 letras; letras, números, espacios y . , - ' º ª /
 *  - numero: un número de 1 a 99999 con una letra opcional (12, 12B, 12 B) o "s/n"
 *  - pisoPuerta (opcional): letras, números, espacios y . , - º ª /
 *  - codigoPostal: 5 cifras, de 01000 a 52999, y de la provincia elegida
 *  - ciudad: sin números ni símbolos; letras, espacios, guiones, apóstrofos y puntos; al menos 2 letras
 *  - provincia: una de las 52 de la lista
 *
 * Los patrones admiten el texto vacío a propósito: de los campos vacíos se encarga {@code @NotBlank},
 * así un campo vacío da un único error ("es obligatoria") y no dos.
 * No lleva el id del usuario: el cliente sale de la sesión, nunca de los datos que envía el navegador.
 *
 * @param calle        nombre de la vía (obligatorio)
 * @param numero       número de la vía (obligatorio)
 * @param pisoPuerta   piso, puerta o escalera (opcional)
 * @param codigoPostal código postal español de 5 cifras (obligatorio)
 * @param ciudad       localidad (obligatoria)
 * @param provincia    una de las 52 provincias (obligatoria)
 */
public record DireccionPeticion(
        @NotBlank(message = "La calle es obligatoria")
        @Size(max = DireccionPeticion.CALLE_MAXIMA, message = "La calle no puede superar los 150 caracteres")
        @Pattern(regexp = DireccionPeticion.PATRON_CALLE, message = DireccionPeticion.MENSAJE_CALLE)
        String calle,

        @NotBlank(message = "El número es obligatorio")
        @Size(max = DireccionPeticion.NUMERO_MAXIMO, message = "El número no puede superar los 10 caracteres")
        @Pattern(regexp = DireccionPeticion.PATRON_NUMERO, message = DireccionPeticion.MENSAJE_NUMERO)
        String numero,

        @Size(max = DireccionPeticion.PISO_MAXIMO, message = "El piso o puerta no puede superar los 50 caracteres")
        @Pattern(regexp = DireccionPeticion.PATRON_PISO, message = DireccionPeticion.MENSAJE_PISO)
        String pisoPuerta,

        @NotBlank(message = "El código postal es obligatorio")
        @Pattern(regexp = DireccionPeticion.PATRON_CODIGO_POSTAL, message = DireccionPeticion.MENSAJE_CODIGO_POSTAL)
        String codigoPostal,

        @NotBlank(message = "La ciudad es obligatoria")
        @Size(max = DireccionPeticion.LUGAR_MAXIMO, message = "La ciudad no puede superar los 100 caracteres")
        @Pattern(regexp = DireccionPeticion.PATRON_CIUDAD, message = DireccionPeticion.MENSAJE_CIUDAD)
        String ciudad,

        @NotBlank(message = "La provincia es obligatoria")
        String provincia) {

    public static final int CALLE_MAXIMA = 150;
    public static final int NUMERO_MAXIMO = 10;
    public static final int PISO_MAXIMO = 50;
    public static final int LUGAR_MAXIMO = 100;

    /** Letras, también con tilde, diéresis, ñ o ç (rango Latin-1 sin los signos × y ÷). */
    private static final String LETRAS = "A-Za-zÀ-ÖØ-öø-ÿ";
    /** Los dos apóstrofos que se escriben: el recto (') y el tipográfico (’). */
    private static final String APOSTROFOS = "'’";
    /** Los indicadores ordinales de "3º" o "1ª". */
    private static final String ORDINALES = "ºª";

    /** Empieza por letra, tiene al menos 3 letras y solo usa letras, números, espacios y . , - ' º ª / */
    public static final String PATRON_CALLE = "^(?:(?=(?:[^" + LETRAS + "]*[" + LETRAS + "]){3})"
            + "[" + LETRAS + "][" + LETRAS + "0-9 .," + APOSTROFOS + ORDINALES + "/-]*)?$";
    /** De 1 a 99999 con una letra opcional (12, 12B, 12 B), o "s/n" */
    public static final String PATRON_NUMERO = "^(?:[1-9][0-9]{0,4}(?: ?[A-Za-z])?|[sS]/[nN])?$";
    /** Letras, números, espacios y . , - º ª / (empezando por letra o número) */
    public static final String PATRON_PISO = "^(?:[" + LETRAS + "0-9" + ORDINALES + "]"
            + "[" + LETRAS + "0-9" + ORDINALES + " .,/-]*)?$";
    /** Solo números: 5 cifras y las dos primeras entre 01 y 52 (los códigos de las provincias) */
    public static final String PATRON_CODIGO_POSTAL = "^(?:(?:0[1-9]|[1-4]\\d|5[0-2])\\d{3})?$";
    /** Empieza por letra, al menos 2 letras, sin números: letras, espacios, guiones, apóstrofos y puntos */
    public static final String PATRON_CIUDAD = "^(?:(?=(?:[^" + LETRAS + "]*[" + LETRAS + "]){2})"
            + "[" + LETRAS + "][" + LETRAS + " ." + APOSTROFOS + "-]*)?$";

    // Mensajes cortos, con un ejemplo de cómo se escribe bien el dato (los mismos que enseña el formulario)
    public static final String MENSAJE_CALLE = "Calle no válida. Ej.: Calle Toledo";
    public static final String MENSAJE_NUMERO = "Número no válido. Ej.: 12, 12B o s/n";
    public static final String MENSAJE_PISO = "Piso no válido. Ej.: 3º B";
    public static final String MENSAJE_CODIGO_POSTAL = "Código postal español no válido. Ej.: 13001";
    public static final String MENSAJE_CIUDAD = "Ciudad no válida: solo letras. Ej.: Ciudad Real";

    /**
     * Regla: la provincia tiene que ser una de las 52 de la lista (no se acepta cualquier texto).
     * Bean Validation la comprueba como la propiedad "provinciaDeLaLista".
     *
     * @return true si es una provincia de la lista o si está vacía (de eso avisa @NotBlank)
     */
    @AssertTrue(message = "Elige una provincia de la lista")
    public boolean isProvinciaDeLaLista() {
        return provincia == null || provincia.isBlank() || ProvinciaEspanola.buscarPorNombre(provincia).isPresent();
    }

    /**
     * Regla: el código postal tiene que ser de la provincia elegida (13001 es de Ciudad Real, no de Albacete).
     * Solo se comprueba cuando el código postal y la provincia ya son válidos, para no repetir errores.
     *
     * @return true si coinciden o si alguno de los dos ya tiene otro error
     */
    @AssertTrue(message = "El código postal no corresponde a la provincia elegida")
    public boolean isCodigoPostalDeLaProvincia() {
        if (codigoPostal == null || codigoPostal.isBlank() || !codigoPostal.matches(PATRON_CODIGO_POSTAL)) {
            return true;
        }
        return ProvinciaEspanola.buscarPorNombre(provincia)
                .map(provinciaElegida -> provinciaElegida.esDelCodigoPostal(codigoPostal))
                .orElse(true);
    }
}
