package esibuy.identidad.service;

import java.time.Instant;
import java.util.Objects;

/**
 * Indica que un usuario ha alcanzado el límite de envíos de códigos.
 */
public class LimiteEnvioCodigoCorreoException extends RuntimeException {

    private final Instant disponibleDesde;

    public LimiteEnvioCodigoCorreoException(Instant disponibleDesde) {
        super("Se ha alcanzado el límite de envíos de códigos");
        this.disponibleDesde = Objects.requireNonNull(disponibleDesde);
    }

    public Instant getDisponibleDesde() {
        return disponibleDesde;
    }
}
