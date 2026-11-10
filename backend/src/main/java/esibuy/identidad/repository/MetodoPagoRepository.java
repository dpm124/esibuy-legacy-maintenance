package esibuy.identidad.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.MetodoPago;

/**
 * Acceso a la colección "metodosPago" de MongoDB (HU-10, HU-11, HU-13 y HU-14).
 *
 * Como DireccionRepository: es una interfaz sin código y Spring Data crea la implementación al arrancar.
 * Hereda save, findById, deleteById, etc. de {@code MongoRepository}.
 */
public interface MetodoPagoRepository extends MongoRepository<MetodoPago, String> {

    /**
     * Busca los métodos de pago de un cliente, del más reciente al más antiguo.
     * Spring Data genera la consulta a partir del nombre: filtra por usuarioId y ordena por fechaCreacion descendente.
     *
     * @param usuarioId id del usuario cliente
     * @return sus métodos de pago (lista vacía si no tiene ninguno)
     */
    List<MetodoPago> findByUsuarioIdOrderByFechaCreacionDesc(String usuarioId);

    /**
     * HU-13 y HU-14: busca un método de pago por su id, pero solo si es del cliente indicado.
     * Así un cliente no puede modificar ni eliminar el método de otro aunque conozca su id.
     *
     * @param id        id del método de pago
     * @param usuarioId id del usuario cliente de la sesión
     * @return el método, o vacío si no existe o es de otro cliente
     */
    Optional<MetodoPago> findByIdAndUsuarioId(String id, String usuarioId);
}
