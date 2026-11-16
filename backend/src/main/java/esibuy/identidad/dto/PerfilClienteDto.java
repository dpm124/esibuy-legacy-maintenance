package esibuy.identidad.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Set;

import esibuy.identidad.model.TipoCliente;

/** Perfil del cliente autenticado (HU-03 y HDU 48.1). No incluye la contraseña ni su hash. */
public record PerfilClienteDto(
        String nombre,
        String apellidos,
        String email,
        String dni,
        String telefono,
        LocalDate fechaNacimiento,
        TipoCliente tipoCliente,
        String imagen,
        Instant fechaRegistro,
        Set<String> categoriasFavoritas) {

    // Constructor de retrocompatibilidad para que los tests antiguos no se rompan
    public PerfilClienteDto(
            String nombre,
            String apellidos,
            String email,
            String dni,
            String telefono,
            LocalDate fechaNacimiento,
            TipoCliente tipoCliente,
            String imagen,
            Instant fechaRegistro) {
        this(nombre, apellidos, email, dni, telefono, fechaNacimiento, tipoCliente, imagen, fechaRegistro, Collections.emptySet());
    }
}