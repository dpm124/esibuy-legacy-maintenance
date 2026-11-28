package esibuy.identidad.repository;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

import esibuy.identidad.model.RegistroBloqueo;

/**
 * Repositorio de eventos de bloqueo para revisión administrativa.
 */
@Repository
public interface RegistroBloqueoRepository extends MongoRepository<RegistroBloqueo, String> {

    List<RegistroBloqueo> findByFactorOrderByFechaBloqueoDesc(String factor);

    List<RegistroBloqueo> findByIdentificadorAnonimizadoOrderByFechaBloqueoDesc(String identificadorAnonimizado);
}
