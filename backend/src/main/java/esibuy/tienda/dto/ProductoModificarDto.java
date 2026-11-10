package esibuy.tienda.dto;

import java.util.List;

import org.bson.types.ObjectId;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.annotation.JsonAnySetter;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record ProductoModificarDto(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 200, message = "El nombre no puede superar los 200 caracteres")
        String nombre,

        @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres")
        String descripcion,

        @NotNull(message = "El precio es obligatorio")
        @PositiveOrZero(message = "El precio no puede ser negativo")
        @DecimalMax(value = "1.7976931348623157E308", message = "El precio supera el máximo admitido")
        Double precio,

        @DecimalMin(value = "0.0", message = "El descuento debe estar entre 0 y 100")
        @DecimalMax(value = "100.0", message = "El descuento debe estar entre 0 y 100")
        Double descuento,

        @DecimalMin(value = "0.0", message = "El descuento premium debe estar entre 0 y 100")
        @DecimalMax(value = "100.0", message = "El descuento premium debe estar entre 0 y 100")
        Double descuentoPremium,

        @NotNull(message = "El stock es obligatorio")
        @PositiveOrZero(message = "El stock no puede ser negativo")
        @Max(value = Integer.MAX_VALUE, message = "El stock supera el máximo admitido")
        Integer stock,

        @NotNull(message = "Indica si el producto debe estar visible")
        Boolean disponible,

        @Size(max = 2048, message = "La dirección de imagen no puede superar los 2048 caracteres")
        String imagen,

        @NotEmpty(message = "Debes seleccionar al menos una categoría")
        List<@Pattern(regexp = "^[a-fA-F0-9]{24}$", message = "La categoría seleccionada no es válida") String> categorias,

        @NotNull(message = "Indica si el producto es exclusivo Premium")
        Boolean soloPremium) {

    /**
     * Qué: Rechaza propiedades que no formen parte de los datos editables.
     * Para qué: Impedir que la petición intente modificar el propietario, id o fecha de creación.
     * Cómo: Jackson enruta aquí cualquier propiedad desconocida y la petición se convierte en HTTP 400.
     */
    @JsonAnySetter
    public void rechazarCampoNoPermitido(String nombre, Object valor) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El campo '" + nombre + "' no se puede modificar");
    }

    /**
     * Qué: Convierte los identificadores de categorías.
     * Para qué: Prepararlos para el documento de producto de MongoDB.
     * Cómo: Transforma cada cadena en un ObjectId.
     */
    public List<ObjectId> categoriasComoObjectIds() {
        return categorias.stream().map(ObjectId::new).toList();
    }
}
