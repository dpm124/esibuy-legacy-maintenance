package esibuy.identidad.dto;

import java.time.LocalDate;

import esibuy.identidad.model.TipoCliente;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos que el administrador puede modificar (HU-25). La contraseña no forma parte de la petición. */
public record EdicionUsuarioPeticion(

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    String nombre,

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
    String apellidos,

    @NotBlank(message = "El email es obligatorio")
    @Email(regexp = PatronesValidacion.EMAIL, message = "El formato del email no es válido")
    @Size(max = 254, message = "El email es demasiado largo")
    String email,

    @Pattern(regexp = PatronesValidacion.TELEFONO, message = "El teléfono debe contener exactamente 9 dígitos")
    String telefono,

    @Size(max = 20, message = "El DNI no puede superar los 20 caracteres")
    String dni,

    LocalDate fechaNacimiento,

    TipoCliente tipoCliente,

    @Size(max = 150, message = "El nombre comercial no puede superar los 150 caracteres")
    String nombreComercial,

    String categoriaId,

    @Size(max = 100, message = "La sede no puede superar los 100 caracteres")
    String sede
) {
}
