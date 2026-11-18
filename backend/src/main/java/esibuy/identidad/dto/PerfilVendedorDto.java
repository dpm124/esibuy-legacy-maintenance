package esibuy.identidad.dto;

import java.time.Instant;

/** Perfil del vendedor autenticado (HDU 332). No incluye la contraseña ni su hash. */
public record PerfilVendedorDto(
        String nombre,
        String apellidos,
        String email,
        String nombreComercial,
        String categoriaId,
        String dni,
        String telefono,
        String imagen,
        Instant fechaRegistro) {
}