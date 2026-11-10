package esibuy.tienda.mapper;

import esibuy.tienda.dto.ValoracionRespuestaDto;
import esibuy.tienda.model.Valoracion;

public final class ValoracionMapper {

    private ValoracionMapper() {
    }

    /**
     * Qué: Convierte una valoración guardada en su respuesta para el frontend.
     * Para qué: No exponer el documento interno ni el id del cliente.
     * Cómo: Copia producto, puntuación y fecha.
     */
    public static ValoracionRespuestaDto aRespuesta(Valoracion valoracion) {
        return new ValoracionRespuestaDto(
                valoracion.getProductoId().toHexString(),
                valoracion.getPuntuacion(),
                valoracion.getFecha());
    }
}
