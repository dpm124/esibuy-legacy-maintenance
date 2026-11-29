package esibuy.identidad.service;

import java.time.Instant;
import java.util.Objects;

import esibuy.identidad.dto.TipoLimiteEnvioCodigo;

/**
 * Indica que un usuario ha alcanzado el límite de envíos de códigos.
 */
public class LimiteEnvioCodigoCorreoException extends RuntimeException {

    private final Instant disponibleDesde;
    private final TipoLimiteEnvioCodigo tipoLimite;

    public LimiteEnvioCodigoCorreoException(
            Instant disponibleDesde,
            TipoLimiteEnvioCodigo tipoLimite) {
        super("Se ha alcanzado el límite de envíos de códigos");
        this.disponibleDesde = Objects.requireNonNull(disponibleDesde);
        this.tipoLimite = Objects.requireNonNull(tipoLimite);
    }

    public Instant getDisponibleDesde() {
        return disponibleDesde;
    }

    public TipoLimiteEnvioCodigo getTipoLimite() {
        return tipoLimite;
    }
}
