package esibuy.tienda.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ProductoCrearDto(
                @NotBlank(message = "El nombre es obligatorio") @Size(max = 200, message = "El nombre no puede superar los 200 caracteres") String nombre,

                @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres") String descripcion,

                @NotNull(message = "El precio es obligatorio") @PositiveOrZero(message = "El precio no puede ser negativo") @DecimalMax(value = "1.7976931348623157E308", message = "El precio supera el máximo admitido por la base de datos") Double precio,

                @DecimalMin(value = "0.0", message = "El descuento debe estar entre 0 y 100") @DecimalMax(value = "100.0", message = "El descuento debe estar entre 0 y 100") Double descuento,

                @DecimalMin(value = "0.0", message = "El descuento premium debe estar entre 0 y 100") @DecimalMax(value = "100.0", message = "El descuento premium debe estar entre 0 y 100") Double descuentoPremium,

                @PositiveOrZero(message = "El stock no puede ser negativo") @Max(value = 2147483647, message = "El stock supera el máximo admitido por la base de datos") Integer stock,

                @NotNull(message = "Indica si el producto debe estar visible") Boolean disponible,

                @Size(max = 2048, message = "La dirección de imagen no puede superar los 2048 caracteres") String imagen,

                @NotEmpty(message = "Debes seleccionar al menos una categoría") List<@Pattern(regexp = "^[a-fA-F0-9]{24}$", message = "La categoría seleccionada no es válida") String> categorias,

                Boolean soloPremium) {

        /**
         * Qué: Mantiene disponible el constructor anterior del DTO.
         * Para qué: Permitir que los clientes existentes omitan la marca de exclusividad Premium.
         * Cómo: Delega al constructor principal asignando null a soloPremium.
         */
        public ProductoCrearDto(String nombre, String descripcion, Double precio, Double descuento,
                        Double descuentoPremium, Integer stock, Boolean disponible, String imagen,
                        List<String> categorias) {
                this(nombre, descripcion, precio, descuento, descuentoPremium, stock, disponible, imagen, categorias,
                                null);
        }
}
