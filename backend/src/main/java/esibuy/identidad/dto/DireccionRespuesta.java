package esibuy.identidad.dto;

/**
 * DTO (objeto de transferencia de datos): la dirección tal y como se envía al frontend en JSON.
 *
 * Se usa en lugar de la clase {@code Direccion} para elegir qué datos salen de la API:
 * no incluye el id del usuario ni la fecha de creación, porque el cliente no los necesita
 * (y así no se expone información interna).
 *
 * Es un {@code record}: Java genera solo el constructor, los getters, equals y toString.
 *
 * @param id                   id de la dirección (lo usan modificar y eliminar, HU-08 y HU-09)
 * @param calle                nombre de la vía
 * @param numero               número de la vía
 * @param pisoPuerta           piso, puerta o escalera (null si no tiene)
 * @param codigoPostal         código postal de 5 cifras
 * @param ciudad               localidad
 * @param provincia            provincia
 * @param enPedidoSinFinalizar HU-08 y HU-09: true si está en un pedido pagado que todavía no ha finalizado;
 *                             mientras lo esté, no se puede modificar ni eliminar (la página desactiva sus botones)
 */
public record DireccionRespuesta(
        String id,
        String calle,
        String numero,
        String pisoPuerta,
        String codigoPostal,
        String ciudad,
        String provincia,
        boolean enPedidoSinFinalizar) {

    /**
     * Qué: dirección que no está en ningún pedido pagado sin finalizar (la recién añadida o la recién modificada).
     * Para qué: no tener que escribir "false" en cada sitio que crea una respuesta de esas.
     *
     * @param id           id de la dirección
     * @param calle        nombre de la vía
     * @param numero       número de la vía
     * @param pisoPuerta   piso, puerta o escalera (null si no tiene)
     * @param codigoPostal código postal de 5 cifras
     * @param ciudad       localidad
     * @param provincia    provincia
     */
    public DireccionRespuesta(String id, String calle, String numero, String pisoPuerta, String codigoPostal,
            String ciudad, String provincia) {
        this(id, calle, numero, pisoPuerta, codigoPostal, ciudad, provincia, false);
    }
}
