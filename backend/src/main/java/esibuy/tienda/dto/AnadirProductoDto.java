package esibuy.tienda.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/**
 * Qué: Petición para añadir un producto a la cesta (HU-39).
 * Para qué: Recibir qué producto quiere el cliente y cuántas unidades, validados antes de llegar al servicio.
 * Cómo: Record con validaciones de Bean Validation; si la cantidad no viene, el servicio usa 1.
 */
public record AnadirProductoDto(
        @NotBlank(message = "El producto es obligatorio")
        @Pattern(regexp = "^[a-fA-F0-9]{24}$", message = "El producto indicado no es válido")
        String productoId,

        @Min(value = 1, message = "La cantidad mínima es 1")
        @Max(value = 99, message = "La cantidad máxima por producto es 99")
        Integer cantidad) {
}