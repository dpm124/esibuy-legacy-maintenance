package esibuy.identidad.dto;

/**
 * DTO: un método de pago tal y como se envía al frontend en JSON (HU-10).
 *
 * Aquí está la condición "sin exponer datos sensibles": nunca lleva el teléfono, el correo ni el IBAN
 * enteros, solo {@code detalle}, que ya viene oculto desde el backend ("•••• 4242", "••• ••• 678"…).
 * Así esos datos no salen del servidor aunque alguien mire las respuestas de la API en el navegador.
 * Tampoco lleva el id del usuario ni la fecha de creación (información interna).
 *
 * @param id         id del método (lo usarán modificar y eliminar, HU-13 y HU-14)
 * @param codigoTipo código del tipo, por ejemplo "VISA"
 * @param tipo       nombre del tipo, por ejemplo "Visa"
 * @param categoria  familia del tipo ("TARJETA", "BIZUM", "CARTERA_DIGITAL", "CUENTA_BANCARIA"); null si el tipo ya no existe
 * @param logo       ruta de la imagen del tipo en el backend; null si el tipo ya no existe
 * @param titular    titular de la tarjeta o de la cuenta (null en Bizum y en las carteras digitales)
 * @param detalle    dato que identifica el método, ya oculto
 * @param caducidad  caducidad de la tarjeta (null si no es tarjeta)
 */
public record MetodoPagoRespuesta(
        String id,
        String codigoTipo,
        String tipo,
        String categoria,
        String logo,
        String titular,
        String detalle,
        String caducidad) {
}
