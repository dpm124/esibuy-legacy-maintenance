
package esibuy.identidad.dto;

import java.time.Instant;
import esibuy.identidad.model.EstadoAutenticacion;

/**
 * Información devuelta al iniciar un proceso de autenticación parcial.
 *
 * El token temporal no concede acceso a los recursos protegidos.
 */
public record ProcesoAutenticacionCreado(
        String tokenProceso,
        EstadoAutenticacion estado,
        Instant fechaExpiracion
) {
}

