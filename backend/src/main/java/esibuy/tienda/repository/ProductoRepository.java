/*

Repositorio encargado de realizar las operaciones de acceso a MongoDB
relacionadas con los productos.


Se ha creado para no tener que escribir manualmente las consultas de
MongoDB desde el Service.


Al extender MongoRepository, Spring Data MongoDB proporciona
automáticamente las operaciones básicas de guardar, buscar, modificar
y eliminar productos.


Además, se define el método findByVendedorId para obtener únicamente
los productos pertenecientes a un vendedor determinado.
*/


package esibuy.tienda.repository;

import java.util.List;
import java.util.Optional;

import org.bson.types.ObjectId;
import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.tienda.model.Producto;

public interface ProductoRepository
        extends MongoRepository<Producto, ObjectId> {

    List<Producto> findByVendedorId(ObjectId vendedorId);

    /**
     * Qué: Busca un producto asociado a un vendedor concreto.
     * Para qué: Evitar devolver productos propiedad de otro vendedor.
     * Cómo: Spring Data filtra simultáneamente por id del producto y vendedor.
     */
    Optional<Producto> findByIdAndVendedorId(ObjectId id, ObjectId vendedorId);

    /**
     * Qué: Busca productos habilitados que tengan stock positivo.
     * Para qué: Proporcionar a clientes Premium todos los productos disponibles.
     * Cómo: Spring Data deriva la consulta a partir del nombre del método.
     */
    List<Producto> findByDisponibleTrueAndStockGreaterThan(int stockMinimo);

}