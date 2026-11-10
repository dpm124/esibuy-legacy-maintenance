package esibuy.identidad.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.Direccion;

/**
 * Acceso a la colección "direcciones" de MongoDB (HU-04, HU-05, HU-08 y HU-09).
 *
 * Es una interfaz sin código: Spring Data crea la implementación al arrancar la aplicación.
 * Al heredar de {@code MongoRepository<Direccion, String>} ya tiene save, findById, deleteById, etc.
 * ("Direccion" es la clase que guarda y "String" el tipo de su id).
 */
public interface DireccionRepository extends MongoRepository<Direccion, String> {

    /**
     * Busca las direcciones de un cliente, de la más reciente a la más antigua.
     *
     * Spring Data genera la consulta a partir del nombre del método:
     * "findByUsuarioId" filtra por el campo usuarioId y "OrderByFechaCreacionDesc"
     * ordena por fechaCreacion de mayor a menor.
     *
     * @param usuarioId id del usuario cliente
     * @return sus direcciones (lista vacía si no tiene ninguna)
     */
    List<Direccion> findByUsuarioIdOrderByFechaCreacionDesc(String usuarioId);

    /**
     * HU-08 y HU-09: busca una dirección por su id, pero solo si es del cliente indicado.
     * Así un cliente no puede modificar ni eliminar la dirección de otro aunque conozca su id:
     * para él es como si no existiera.
     *
     * @param id        id de la dirección
     * @param usuarioId id del usuario cliente de la sesión
     * @return la dirección, o vacío si no existe o es de otro cliente
     */
    Optional<Direccion> findByIdAndUsuarioId(String id, String usuarioId);
}
