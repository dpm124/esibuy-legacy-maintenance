package esibuy.identidad.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CrearAdministradorPeticion(

        @NotBlank(message = "El nombre es obligatorio") @Size(max = 100, message = "El nombre no puede superar los 100 caracteres") String nombre,

        @NotBlank(message = "Los apellidos son obligatorios") @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres") String apellidos,

        @NotBlank(message = "El email es obligatorio") @Email(regexp = PatronesValidacion.EMAIL, message = "El formato del email no es válido") @Size(max = 254, message = "El email es demasiado largo") String email,

        @NotBlank(message = "La contraseña es obligatoria") String password,

        @Size(max = 100, message = "La sede no puede superar los 100 caracteres") String sede) {
}
