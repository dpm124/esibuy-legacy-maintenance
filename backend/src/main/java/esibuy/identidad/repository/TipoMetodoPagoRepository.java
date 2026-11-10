package esibuy.identidad.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.TipoMetodoPago;

/**
 * Acceso a la colección "tiposMetodoPago": los métodos de pago que ofrece la plataforma (HU-10 y HU-11).
 *
 * La HU-10 usa findAll() (heredado de MongoRepository) para saber el logo y la categoría de cada método
 * guardado, también de los tipos que ya no se ofrecen. La HU-11 usa las dos consultas de abajo, que solo
 * tienen en cuenta los tipos activos: son los únicos que se pueden elegir al añadir un método de pago.
 *
 * Spring Data crea las consultas a partir del nombre de cada método, sin escribir código.
 */
public interface TipoMetodoPagoRepository extends MongoRepository<TipoMetodoPago, String> {

    /**
     * HU-11: tipos que se pueden elegir en el desplegable del formulario, en el orden de la plataforma.
     * Filtra por activo = true y ordena por el campo "orden" de menor a mayor.
     *
     * @return los tipos activos (Visa, Mastercard, Bizum…), el primero el de orden 1
     */
    List<TipoMetodoPago> findByActivoTrueOrderByOrdenAsc();

    /**
     * HU-11: busca el tipo elegido en el formulario, solo si se sigue ofreciendo.
     * Filtra por codigo y por activo = true.
     *
     * @param codigo código del tipo, por ejemplo "VISA"
     * @return el tipo, o vacío si no existe o ya no se ofrece
     */
    Optional<TipoMetodoPago> findByCodigoAndActivoTrue(String codigo);
}
