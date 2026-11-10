package esibuy.identidad.mapper;

import esibuy.identidad.dto.DireccionRespuesta;
import esibuy.identidad.model.Direccion;

/**
 * Convierte las direcciones de la base de datos ({@code Direccion}) en los datos que recibe
 * el frontend ({@code DireccionRespuesta}). Así la conversión está en un único sitio.
 * Mismo patrón que CategoriaMapper y ProductoMapper.
 */
public final class DireccionMapper {

    /**
     * Clase de utilidad: solo tiene métodos estáticos, así que el constructor es privado
     * para que nadie cree objetos de ella.
     */
    private DireccionMapper() {
    }

    /**
     * Pasa una dirección guardada a su versión para el frontend (sin el id del usuario), indicando que no está
     * en ningún pedido pagado sin finalizar (la recién añadida o la recién modificada).
     *
     * @param direccion dirección leída de MongoDB
     * @return los datos de la dirección que se muestran al cliente
     */
    public static DireccionRespuesta aRespuesta(Direccion direccion) {
        return aRespuesta(direccion, false);
    }

    /**
     * Pasa una dirección guardada a su versión para el frontend (sin el id del usuario).
     *
     * @param direccion            dirección leída de MongoDB
     * @param enPedidoSinFinalizar true si está en un pedido pagado que todavía no ha finalizado (HU-08 y HU-09)
     * @return los datos de la dirección que se muestran al cliente
     */
    public static DireccionRespuesta aRespuesta(Direccion direccion, boolean enPedidoSinFinalizar) {
        // Se copian uno a uno los campos que el cliente puede ver
        return new DireccionRespuesta(
                direccion.getId(),
                direccion.getCalle(),
                direccion.getNumero(),
                direccion.getPisoPuerta(),
                direccion.getCodigoPostal(),
                direccion.getCiudad(),
                direccion.getProvincia(),
                enPedidoSinFinalizar);
    }
}
