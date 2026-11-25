package esibuy.tienda.repository;

import esibuy.tienda.model.ListaProductos;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ListaProductosRepository extends MongoRepository<ListaProductos, String> {
    
    // HU-23: Obtener todas las listas de un cliente
    List<ListaProductos> findByUsuarioId(String usuarioId);
    
    // Buscar la lista protegida de Favoritos de un cliente específico
    Optional<ListaProductos> findByUsuarioIdAndEsFavoritosTrue(String usuarioId);

    /** Favoritos que contienen el producto indicado. */
    List<ListaProductos> findByProductosIdContainingAndEsFavoritosTrue(String productoId);
    
    // Comprobar si ya existe una lista con ese nombre para ese usuario 
    boolean existsByUsuarioIdAndNombreIgnoreCase(String usuarioId, String nombre);
}
