package esibuy.tienda.repository;

import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.tienda.model.Valoracion;

/*
Repositorio de valoraciones de productos (HU-19). Spring Data genera las consultas a partir del nombre
de cada método.
*/
public interface ValoracionRepository extends MongoRepository<Valoracion, ObjectId> {

    /**
     * Qué: Comprueba si un cliente ya valoró un producto.
     * Para qué: Impedir una segunda valoración del mismo producto (HU-19).
     * Cómo: Spring Data filtra por clienteId y productoId.
     */
    boolean existsByClienteIdAndProductoId(ObjectId clienteId, ObjectId productoId);

    /**
     * Qué: Busca la valoración de un cliente a un producto.
     * Para qué: Mostrar al cliente la puntuación que ya dio (HU-19).
     * Cómo: Spring Data filtra por clienteId y productoId.
     */
    Optional<Valoracion> findByClienteIdAndProductoId(ObjectId clienteId, ObjectId productoId);
}
