package esibuy.identidad.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistroVendedorPeticion(

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    String nombre,

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
    String apellidos,

    @NotBlank(message = "Debes seleccionar una categoría")
    String categoriaId,

    @NotBlank(message = "El nombre comercial es obligatorio")
    @Size(max = 150, message = "El nombre comercial no puede superar los 150 caracteres")
    String nombreComercial,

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

    @Pattern(
        regexp = "^\\d{9}$",
        message = "El teléfono debe contener exactamente 9 dígitos"
    )
    String telefono,

    String imagen

) {}