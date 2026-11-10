package esibuy.identidad.model;

/**
 * Familia de un método de pago (HU-10 y HU-11). Agrupa los tipos que piden los mismos datos:
 * Visa y Mastercard son las dos TARJETA, y PayPal y Google Pay son las dos CARTERA_DIGITAL, así que cada pareja
 * comparte formulario y forma de mostrarse.
 *
 * La categoría decide:
 *  - qué datos se guardan del método (y qué campos enseña el formulario de la HU-11);
 *  - cómo se ocultan esos datos al enseñarlos, para no exponer información sensible (MetodoPagoMapper).
 */
public enum CategoriaMetodoPago {

    /** Tarjeta: titular, últimos 4 dígitos y caducidad. Del número de la tarjeta nunca se guarda más. */
    TARJETA,

    /** Bizum: número de teléfono. */
    BIZUM,

    /** Cartera digital (PayPal, Google Pay): correo electrónico de la cuenta. */
    CARTERA_DIGITAL,

    /** Cuenta bancaria: titular e IBAN. */
    CUENTA_BANCARIA
}
