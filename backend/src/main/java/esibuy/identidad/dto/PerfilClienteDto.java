package esibuy.identidad.dto;

import java.time.Instant;
import java.time.LocalDate;

import esibuy.identidad.model.TipoCliente;

/** Perfil del cliente autenticado (HU-03). No incluye la contraseña ni su hash. */
public record PerfilClienteDto(
        String nombre,
        String apellidos,
        String email,
        String dni,
        String telefono,
        LocalDate fechaNacimiento,
        TipoCliente tipoCliente,
        String imagen,
        Instant fechaRegistro) {
}
