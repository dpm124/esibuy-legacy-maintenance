package esibuy.tienda.mapper;

import esibuy.tienda.dto.CategoriaRespuesta;
import esibuy.tienda.model.Categoria;

public final class CategoriaMapper {

    private CategoriaMapper() {
    }

    /**
     * Qué: Convierte una categoría en respuesta.
     * Para qué: Presentar sus datos desde la API.
     * Cómo: Copia el identificador, nombre, descripción y fechas al DTO.
     */
    public static CategoriaRespuesta aRespuesta(Categoria categoria) {
        return new CategoriaRespuesta(
                categoria.getId(),
                categoria.getNombre(),
                categoria.getDescripcion(),
                categoria.getFechaCreacion(),
                categoria.getFechaModificacion());
    }
}
