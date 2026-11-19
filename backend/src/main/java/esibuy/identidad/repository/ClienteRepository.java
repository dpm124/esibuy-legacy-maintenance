package esibuy.identidad.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.Cliente;

public interface ClienteRepository
        extends MongoRepository<Cliente, String> {

    Optional<Cliente> findByUsuarioId(String usuarioId);

    /**
     * Qué: Busca los clientes que tienen alguna de las categorías indicadas entre sus favoritas.
     * Para qué: Saber a quién avisar cuando se publica un producto nuevo (HDU 292).
     * Cómo: Spring Data genera un $in sobre el array de categorías favoritas.
     */
    List<Cliente> findByCategoriasFavoritasIn(Collection<String> categorias);
}
