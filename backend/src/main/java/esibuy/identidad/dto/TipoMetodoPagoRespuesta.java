package esibuy.identidad.dto;

/**
 * DTO: un método de pago que ofrece la plataforma, tal y como lo recibe el desplegable del formulario
 * "Añadir método de pago" (HU-11).
 *
 * Con la categoría el frontend sabe qué campos tiene que enseñar al elegirlo (tarjeta: titular, número y
 * caducidad; Bizum: teléfono…), y con el logo, qué imagen poner. No lleva el id de MongoDB, el orden ni si
 * está activo: el frontend no los necesita (solo recibe los activos, ya ordenados).
 *
 * @param codigo    código fijo del tipo ("VISA"): es lo que se envía al guardar el método
 * @param nombre    nombre que ve el cliente ("Visa")
 * @param categoria familia del tipo ("TARJETA", "BIZUM", "CARTERA_DIGITAL" o "CUENTA_BANCARIA")
 * @param logo      ruta de su imagen en el backend ("/imagenes/metodos-pago/visa.svg")
 */
public record TipoMetodoPagoRespuesta(
        String codigo,
        String nombre,
        String categoria,
        String logo) {
}
