package esibuy.identidad.dto;

import java.time.LocalDate;
import java.time.ZoneId;

import esibuy.identidad.model.TipoCliente;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Datos que el cliente puede cambiar de su perfil (HU-35). El email y la contraseña no se modifican aquí. */
public record ModificarPerfilPeticion(

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "El nombre no puede superar los 100 caracteres")
    String nombre,

    @NotBlank(message = "Los apellidos son obligatorios")
    @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
    String apellidos,

    @NotBlank(message = "El DNI es obligatorio")
    @Size(max = 20, message = "El DNI no puede superar los 20 caracteres")
    String dni,

    @NotBlank(message = "El teléfono es obligatorio")
    @Pattern(regexp = PatronesValidacion.TELEFONO, message = "El teléfono debe contener exactamente 9 dígitos")
    String telefono,

    @NotNull(message = "La fecha de nacimiento es obligatoria")
    @Past(message = "La fecha de nacimiento debe ser anterior a hoy")
    LocalDate fechaNacimiento,

    @NotNull(message = "Debes seleccionar un tipo de cliente")
    TipoCliente tipoCliente
) {

    /**
     * Qué: Indica si la fecha de nacimiento corresponde a una persona de al menos 18 años.
     * Para qué: Rechazar con 400 que un cliente modifique su perfil con una fecha de menor de edad
     *     (HU-35).
     * Cómo: Compara la fecha con hoy menos 18 años; si no hay fecha devuelve true y deja que @NotNull
     *     dé el error.
     */
    @AssertTrue(message = "El cliente debe ser mayor de edad")
    public boolean isMayorDeEdad() {
        return fechaNacimiento == null
                || !fechaNacimiento.isAfter(LocalDate.now(ZoneId.systemDefault()).minusYears(18));
    }
}
