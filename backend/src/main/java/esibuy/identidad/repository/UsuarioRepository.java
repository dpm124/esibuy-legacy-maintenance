package esibuy.identidad.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;

public interface UsuarioRepository extends MongoRepository<Usuario, String>, UsuarioRepositoryOperaciones {

    long countByEstado(EstadoUsuario estado);

    boolean existsByEmail(String email);

    /**
     * Qué: Comprueba si OTRO usuario (distinto del indicado) ya usa un email.
     * Para qué: Poder editar un usuario sin cambiar su email sin que choque consigo
     * mismo, y detectar
     * duplicados reales (HU-25).
     * Cómo: Consulta derivada de Spring Data: email igual y _id distinto del id
     * recibido.
     */
    boolean existsByEmailAndIdNot(String email, String id);

    Optional<Usuario> findByEmail(String email);

    long countByRolAndEstado(RolUsuario rol, EstadoUsuario estado);
}