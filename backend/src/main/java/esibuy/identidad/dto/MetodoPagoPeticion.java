package esibuy.identidad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * HU-11: datos de un método de pago nuevo tal y como llegan del formulario "Añadir método de pago" (JSON del POST).
 *
 * El formulario es el mismo para todos los tipos, pero cada familia pide datos distintos, así que aquí están
 * todos los campos posibles y el cliente solo rellena los de la familia del tipo que ha elegido:
 *  - TARJETA (Visa, Mastercard): titular, numeroTarjeta, caducidad y cvc.
 *  - BIZUM: telefono.
 *  - CARTERA_DIGITAL (PayPal, Google Pay): correo.
 *  - CUENTA_BANCARIA: titular e iban.
 * Los campos de otras familias se ignoran: MetodoPagoService solo usa los de la familia del tipo elegido,
 * que busca en la base de datos (nunca se fía de una familia enviada por el navegador).
 *
 * Reglas:
 *  - Aquí, con Bean Validation: que se haya elegido un tipo y que cada dato, si viene, tenga su formato
 *    (tabla de abajo). Si alguna falla, el controlador responde 400 con su mensaje.
 *  - En MetodoPagoService: que estén los datos de la familia elegida, que una Visa empiece por 4 y una
 *    Mastercard por 5 o 2, y que la tarjeta no esté caducada (dependen del tipo o de la fecha de hoy).
 *
 * | Dato | Formato | Ejemplo |
 * |---|---|---|
 * | titular | letras, espacios y . ' ’ - ; empieza por letra y tiene al menos 2 | Laura García López |
 * | numeroTarjeta | 16 cifras, con o sin un espacio cada 4 | 4242 4242 4242 4242 |
 * | caducidad | MM/AA (mes de 01 a 12) | 08/30 |
 * | cvc | 3 cifras | 123 |
 * | telefono | móvil español: 9 cifras que empiezan por 6 o 7 (con o sin espacios) | 612 345 678 |
 * | correo | algo@algo.dominio | laura@example.com |
 * | iban | IBAN español: ES y 22 cifras (con o sin un espacio cada 4) | ES91 2100 0418 4502 0005 1332 |
 *
 * Los patrones admiten el texto vacío a propósito: de los datos que faltan se encarga el servicio, que sabe
 * cuáles pide cada familia. Así un dato vacío da un único error ("Escribe el …") y no dos.
 * El CVC se comprueba, pero NO se guarda nunca (las tiendas no pueden guardarlo: norma PCI DSS).
 * No lleva el id del usuario: el cliente sale de la sesión, nunca de los datos que envía el navegador.
 *
 * @param codigoTipo    código del tipo elegido en el desplegable, por ejemplo "VISA" (obligatorio)
 * @param titular       titular de la tarjeta o de la cuenta bancaria
 * @param numeroTarjeta número de la tarjeta; solo se guardan sus 4 últimas cifras
 * @param caducidad     caducidad de la tarjeta, por ejemplo "12/28"
 * @param cvc           código de seguridad de la tarjeta (se comprueba y se descarta)
 * @param telefono      teléfono de la cuenta de Bizum
 * @param correo        correo de la cartera digital
 * @param iban          IBAN de la cuenta bancaria (se guarda cifrado)
 */
public record MetodoPagoPeticion(
        @NotBlank(message = "Elige un método de pago")
        @Size(max = MetodoPagoPeticion.CODIGO_TIPO_MAXIMO, message = "Elige un método de pago de la lista")
        String codigoTipo,

        @Size(max = MetodoPagoPeticion.TITULAR_MAXIMO, message = "El titular no puede superar los 100 caracteres")
        @Pattern(regexp = MetodoPagoPeticion.PATRON_TITULAR, message = MetodoPagoPeticion.MENSAJE_TITULAR)
        String titular,

        @Pattern(regexp = MetodoPagoPeticion.PATRON_NUMERO_TARJETA, message = MetodoPagoPeticion.MENSAJE_NUMERO_TARJETA)
        String numeroTarjeta,

        @Pattern(regexp = MetodoPagoPeticion.PATRON_CADUCIDAD, message = MetodoPagoPeticion.MENSAJE_CADUCIDAD)
        String caducidad,

        @Pattern(regexp = MetodoPagoPeticion.PATRON_CVC, message = MetodoPagoPeticion.MENSAJE_CVC)
        String cvc,

        @Pattern(regexp = MetodoPagoPeticion.PATRON_TELEFONO, message = MetodoPagoPeticion.MENSAJE_TELEFONO)
        String telefono,

        @Size(max = MetodoPagoPeticion.CORREO_MAXIMO, message = "El correo no puede superar los 150 caracteres")
        @Pattern(regexp = MetodoPagoPeticion.PATRON_CORREO, message = MetodoPagoPeticion.MENSAJE_CORREO)
        String correo,

        @Pattern(regexp = MetodoPagoPeticion.PATRON_IBAN, message = MetodoPagoPeticion.MENSAJE_IBAN)
        String iban) {

    // Tamaños máximos: los mismos que el formulario de Angular (el resto de datos ya los limita su patrón)
    public static final int CODIGO_TIPO_MAXIMO = 30;
    public static final int TITULAR_MAXIMO = 100;
    public static final int CORREO_MAXIMO = 150;

    /** Letras, también con tilde, diéresis, ñ o ç (rango Latin-1 sin los signos × y ÷). */
    private static final String LETRAS = "A-Za-zÀ-ÖØ-öø-ÿ";

    /** Empieza por letra, al menos 2 letras; solo letras, espacios y . ' ’ - */
    public static final String PATRON_TITULAR = "^(?:(?=(?:[^" + LETRAS + "]*[" + LETRAS + "]){2})"
            + "[" + LETRAS + "][" + LETRAS + " .'’-]*)?$";
    /** 16 cifras, con o sin un espacio cada 4 */
    public static final String PATRON_NUMERO_TARJETA = "^(?:(?:\\d{4} ?){3}\\d{4})?$";
    /** MM/AA con el mes de 01 a 12 */
    public static final String PATRON_CADUCIDAD = "^(?:(?:0[1-9]|1[0-2])/\\d{2})?$";
    /** 3 cifras */
    public static final String PATRON_CVC = "^(?:\\d{3})?$";
    /** Móvil español: 9 cifras que empiezan por 6 o 7, con o sin espacios (612 345 678) */
    public static final String PATRON_TELEFONO = "^(?:[67]\\d{2} ?\\d{3} ?\\d{3})?$";
    /** Algo, una arroba, algo, un punto y al menos 2 letras de dominio; sin espacios */
    public static final String PATRON_CORREO = "^(?:[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,})?$";
    /** IBAN español: ES, 2 cifras de control y 20 cifras más, con o sin un espacio cada 4 */
    public static final String PATRON_IBAN = "^(?:ES\\d{2}(?: ?\\d{4}){5})?$";

    // Mensajes cortos, con un ejemplo de cómo se escribe bien el dato (los mismos que enseña el formulario)
    public static final String MENSAJE_TITULAR = "Titular no válido: solo letras. Ej.: Laura García";
    public static final String MENSAJE_NUMERO_TARJETA = "Número de tarjeta no válido: 16 cifras";
    public static final String MENSAJE_CADUCIDAD = "Caducidad no válida. Ej.: 08/30";
    public static final String MENSAJE_CVC = "CVC no válido: 3 cifras";
    public static final String MENSAJE_TELEFONO = "Móvil no válido. Ej.: 612 345 678";
    public static final String MENSAJE_CORREO = "Correo no válido. Ej.: nombre@correo.com";
    public static final String MENSAJE_IBAN = "IBAN español no válido: ES y 22 cifras";

    /**
     * Constructor compacto: Java lo ejecuta al crear la petición (también cuando Spring lee el JSON), antes de
     * comprobar las reglas. Quita los espacios de los extremos de cada dato, para que " 08/30 " no falle por
     * un espacio de más.
     */
    public MetodoPagoPeticion {
        codigoTipo = sinEspaciosEnLosExtremos(codigoTipo);
        titular = sinEspaciosEnLosExtremos(titular);
        numeroTarjeta = sinEspaciosEnLosExtremos(numeroTarjeta);
        caducidad = sinEspaciosEnLosExtremos(caducidad);
        cvc = sinEspaciosEnLosExtremos(cvc);
        telefono = sinEspaciosEnLosExtremos(telefono);
        correo = sinEspaciosEnLosExtremos(correo);
        iban = sinEspaciosEnLosExtremos(iban);
    }

    /**
     * @param texto dato recibido (puede ser null)
     * @return el dato sin espacios en los extremos, o null si era null
     */
    private static String sinEspaciosEnLosExtremos(String texto) {
        return texto == null ? null : texto.trim();
    }
}
