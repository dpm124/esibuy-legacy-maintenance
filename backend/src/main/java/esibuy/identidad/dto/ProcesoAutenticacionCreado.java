package esibuy.identidad.dto;

import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonInclude;
import esibuy.identidad.model.EstadoAutenticacion;

/**
 * Información devuelta al iniciar un proceso de autenticación.
 *
 * Si los factores adicionales están inactivos para un cliente,
 * contiene directamente la sesión definitiva (token JWT).
 * Si los factores están activos, contiene el token y estado del proceso temporal MFA.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProcesoAutenticacionCreado(
        String tokenProceso,
        EstadoAutenticacion estado,
        Instant fechaExpiracion,
        String tokenAcceso,
        String rol,
        String email,
        String nombre,
        String imagen
) {
    public ProcesoAutenticacionCreado(
            String tokenProceso,
            EstadoAutenticacion estado,
            Instant fechaExpiracion) {
        this(tokenProceso, estado, fechaExpiracion, null, null, null, null, null);
    }

    public ProcesoAutenticacionCreado(
            String tokenAcceso,
            String rol,
            String email,
            String nombre,
            String imagen) {
        this(null, null, null, tokenAcceso, rol, email, nombre, imagen);
    }
}
