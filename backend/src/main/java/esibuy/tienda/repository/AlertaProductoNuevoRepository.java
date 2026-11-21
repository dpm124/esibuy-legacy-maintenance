package esibuy.tienda.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.tienda.model.AlertaProductoNuevo;

public interface AlertaProductoNuevoRepository extends MongoRepository<AlertaProductoNuevo, String> {

    /**
     * Qué: Devuelve las 50 alertas más recientes de un cliente.
     * Para qué: Mostrar sus novedades sin que la lista crezca sin límite.
     * Cómo: Spring Data deriva la consulta del nombre del método (filtra por usuario y ordena por fecha).
     */
    List<AlertaProductoNuevo> findTop50ByUsuarioIdOrderByFechaDesc(String usuarioId);

    /**
     * Qué: Devuelve todas las alertas de un cliente.
     * Para qué: Poder aplicar acciones masivas como la eliminación de todas sus alertas.
     * Cómo: Spring Data deriva la consulta filtrando por usuario.
     */
    List<AlertaProductoNuevo> findByUsuarioId(String usuarioId);

    /**
     * Qué: Busca una alerta que pertenezca a un cliente concreto.
     * Para qué: Impedir que un cliente lea o modifique las alertas de otro.
     * Cómo: Spring Data filtra a la vez por id de la alerta y por usuario.
     */
    Optional<AlertaProductoNuevo> findByIdAndUsuarioId(String id, String usuarioId);
}