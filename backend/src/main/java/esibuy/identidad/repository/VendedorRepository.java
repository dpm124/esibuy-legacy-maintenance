package esibuy.identidad.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import esibuy.identidad.model.Vendedor;

public interface VendedorRepository
        extends MongoRepository<Vendedor, String> {

    boolean existsByNombreComercial(String nombreComercial);

    /**
     * Qué: Comprueba si otro vendedor (distinto del usuario indicado) ya usa un
     * nombre comercial.
     * Para qué: Mantener único el nombre comercial al editar un vendedor sin que
     * choque con su propio
     * nombre (HU-25).
     * Cómo: Consulta derivada de Spring Data: nombreComercial igual y usuarioId
     * distinto.
     */
    boolean existsByNombreComercialAndUsuarioIdNot(String nombreComercial, String usuarioId);

    Optional<Vendedor> findByUsuarioId(String usuarioId);
}