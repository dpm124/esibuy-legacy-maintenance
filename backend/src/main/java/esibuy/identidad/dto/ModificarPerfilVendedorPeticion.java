package esibuy.identidad.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos que el vendedor puede modificar en su perfil (HDU 332): el email y la contraseña no se cambian aquí. */
public record ModificarPerfilVendedorPeticion(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
        String nombre,
        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
        String apellidos,
        @NotBlank(message = "El nombre comercial es obligatorio")
        @Size(max = 150, message = "El nombre comercial no puede superar los 150 caracteres")
        String nombreComercial,
        @NotBlank(message = "Debes seleccionar una categoría")
        String categoriaId,
        @NotBlank(message = "El DNI es obligatorio")
        @Size(max = 20, message = "El DNI no puede superar los 20 caracteres")
        String dni,
        @Pattern(regexp = PatronesValidacion.TELEFONO, message = "El teléfono debe contener exactamente 9 dígitos")
        String telefono) {
}