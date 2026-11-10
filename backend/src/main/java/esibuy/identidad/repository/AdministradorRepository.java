package esibuy.identidad.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.Administrador;

public interface AdministradorRepository extends MongoRepository<Administrador, String> {

    /**
     * Qué: Busca la ficha de administrador asociada a un usuario.
     * Para qué: Leer y editar la sede de un administrador (HU-25); puede no existir
     * en cuentas
     * antiguas.
     * Cómo: Consulta derivada de Spring Data por el campo usuarioId; devuelve un
     * Optional.
     */
    Optional<Administrador> findByUsuarioId(String usuarioId);

    /**
     * Qué: Elimina la ficha de administrador de un usuario.
     * Para qué: Completar la baja de un administrador (HU-38) sin dejar su ficha
     * huérfana.
     * Cómo: Consulta derivada de Spring Data que borra por el campo usuarioId.
     */
    void deleteByUsuarioId(String usuarioId);
}
