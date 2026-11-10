package esibuy.identidad.dto;

import java.time.LocalDate;

import esibuy.identidad.model.TipoCliente;

/**
 * Detalle de un usuario para el formulario de edición del administrador (HU-25).
 * Los campos propios de otro rol llegan a null; nunca incluye la contraseña.
 */
public record UsuarioDetalleDto(
        String id,
        String rol,
        String estado,
        String nombre,
        String apellidos,
        String email,
        String telefono,
        String dni,
        LocalDate fechaNacimiento,
        TipoCliente tipoCliente,
        String nombreComercial,
        String categoriaId,
        String sede) {
}
