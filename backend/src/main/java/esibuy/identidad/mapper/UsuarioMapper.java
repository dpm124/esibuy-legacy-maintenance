package esibuy.identidad.mapper;

import org.springframework.stereotype.Component;

import esibuy.identidad.dto.UsuarioResumenDto;
import esibuy.identidad.model.Usuario;

@Component
public class UsuarioMapper {

    /**
     * Qué: Convierte un usuario en un resumen.
     * Para qué: Mostrar sus datos en el panel sin exponer campos sensibles.
     * Cómo: Selecciona los campos del DTO y adapta nombres, rol y estado cuando faltan.
     */
    public UsuarioResumenDto aResumen(Usuario usuario) {
        // El DTO limita la respuesta del panel y evita exponer la contraseña u otros campos sensibles.
        return new UsuarioResumenDto(
                usuario.getId(),
                nombreVisible(usuario),
                usuario.getApellidos() == null ? "" : usuario.getApellidos(),
                usuario.getEmail(),
                usuario.getRol() == null ? null : usuario.getRol().name(),
                usuario.getEstado() == null ? null : usuario.getEstado().name(),
                usuario.getFechaRegistro());
    }

    /** El panel ordena por nombre: si un usuario no lo tiene guardado se muestra su correo. */
    private static String nombreVisible(Usuario usuario) {
        if (usuario.getNombre() != null && !usuario.getNombre().isBlank()) {
            return usuario.getNombre();
        }
        return usuario.getEmail() == null ? "" : usuario.getEmail();
    }
}
