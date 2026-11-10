package esibuy.identidad.dto;

import java.time.LocalDate;
import java.time.ZoneId;

import esibuy.identidad.model.TipoCliente;
import jakarta.validation.constraints.*;

public record RegistroClientePeticion(

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    String nombre,

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
    String apellidos,

    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    LocalDate fechaNacimiento,

    @NotBlank(message = "El DNI es obligatorio")
    @Size(max = 20, message = "El DNI no puede superar los 20 caracteres")
    String dni,


    @NotBlank(message = "El email es obligatorio")
    @Email(
        regexp = "^[a-zA-Z0-9_+&*-]++(?:\\.[a-zA-Z0-9_+&*-]++)*+@(?:[a-zA-Z0-9-]++\\.)++[a-zA-Z]{2,7}$",
        message = "El formato del email no es válido"
    )
    @Size(max = 254, message = "El email es demasiado largo")
    String email,

    @NotBlank(message = "La contraseña es obligatoria")
    String password,

    @NotNull(message = "Debes seleccionar un tipo de cliente")
    TipoCliente tipoCliente,

    @Pattern(
        regexp = "^\\d{9}$",
        message = "El teléfono debe contener exactamente 9 dígitos"
    )
    String telefono,

    String imagen
) {

    @AssertTrue(message = "El cliente debe ser mayor de edad")
    public boolean isMayorDeEdad() {
        return fechaNacimiento == null ||
            !fechaNacimiento.isAfter(
                LocalDate.now(ZoneId.systemDefault()).minusYears(18)
            );
    }
}