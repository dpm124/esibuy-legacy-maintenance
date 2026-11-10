package esibuy.identidad.repository;

import esibuy.identidad.model.Sesion;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface SesionRepository extends MongoRepository<Sesion, String> {

    Optional<Sesion> findByToken(String hashToken);

    /**
     * Qué: Elimina todas las sesiones guardadas de un usuario.
     * Para qué: Que, al dar de baja una cuenta (HU-38), ningún token suyo pueda
     * seguir usándose.
     * Cómo: Es una consulta derivada de Spring Data: borra los documentos de
     * "sesiones" cuyo campo
     * usuarioId coincide.
     */
    void deleteByUsuarioId(String usuarioId);
}
