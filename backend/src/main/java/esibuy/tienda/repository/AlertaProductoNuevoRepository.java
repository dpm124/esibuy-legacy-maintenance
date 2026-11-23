package esibuy.tienda.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.tienda.model.AlertaProductoNuevo;

public interface AlertaProductoNuevoRepository extends MongoRepository<AlertaProductoNuevo, String> {

    /**
     * Qué: Devuelve las 50 alertas activas más recientes de un cliente.
     * Para qué: Mostrar sus novedades sin incluir alertas eliminadas y sin que la lista crezca sin límite.
     * Cómo: Spring Data deriva la consulta filtrando por usuario y activo = true, ordenando por fecha descendente.
     */
    List<AlertaProductoNuevo> findTop50ByUsuarioIdAndActivoTrueOrderByFechaDesc(String usuarioId);

    /**
     * Qué: Devuelve todas las alertas activas de un cliente.
     * Para qué: Poder aplicar acciones masivas como la eliminación de todas sus alertas activas sin cargar el histórico inactivo.
     * Cómo: Spring Data deriva la consulta filtrando por usuario y activo = true.
     */
    List<AlertaProductoNuevo> findByUsuarioIdAndActivoTrue(String usuarioId);

    /**
     * Qué: Busca una alerta activa que pertenezca a un cliente concreto.
     * Para qué: Impedir que un cliente lea, modifique o borre alertas de otro, o interactúe con alertas ya eliminadas.
     * Cómo: Spring Data filtra a la vez por id de la alerta, usuario y activo = true.
     */
    Optional<AlertaProductoNuevo> findByIdAndUsuarioIdAndActivoTrue(String id, String usuarioId);

    /**
     * Qué: Busca una alerta por id y usuario (para compatibilidad de consultas si procede).
     */
    Optional<AlertaProductoNuevo> findByIdAndUsuarioId(String id, String usuarioId);
}