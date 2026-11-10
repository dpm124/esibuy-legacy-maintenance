package esibuy.tienda.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.tienda.model.Categoria;

public interface CategoriaRepository extends MongoRepository<Categoria, String> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, String id);

    List<Categoria> findAllByOrderByNombreAsc();
}